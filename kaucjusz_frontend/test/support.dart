import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:firebase_auth_platform_interface/firebase_auth_platform_interface.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_core_platform_interface/test.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/models/user_sync.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/pet_storage.dart';
import 'package:kaucjusz_go/service/recent_search_service.dart';
import 'package:kaucjusz_go/service/theme_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:shared_preferences/shared_preferences.dart';

final config = PetConfig(
  gracePeriodMinutes: 30,
  tickMinutes: 15,
  hungerDecayPerTick: 1,
  moodDecayEveryNTicks: 2,
  hungryMoodThreshold: 30,
  maxDecayTicks: 500,
  feedCostPoints: 20,
  feedBaseHungerGain: 25,
  feedBaseMoodGain: 10,
  feedBaseXpGain: 20,
  rngVariancePercent: 10,
  baseXpToLevelUp: 100,
  xpStepPerLevel: 50,
  maxOfflineHours: 48,
  maxFutureDriftSeconds: 120,
  maxSyncBatchSize: 50,
  playHungerCost: 10,
  playMinHunger: 15,
  playBaseMoodGain: 25,
  playBaseXpGain: 5,
  feedHappyMoodThreshold: 70,
  feedHappyBonusPercent: 10,
);

PetState petState({
  int hunger = 50,
  int mood = 50,
  int actionSeq = 0,
  int experience = 0,
  String name = "Kaucjusz",
  DateTime? lastInteractionAt,
}) {
  final at = lastInteractionAt ?? DateTime.utc(2026, 12, 1, 12);
  return PetState(
    level: 1,
    experience: experience,
    xpToNextLevel: 100,
    baseHunger: hunger,
    baseMood: mood,
    lastInteractionAt: at,
    currentHunger: hunger,
    currentMood: mood,
    moodState: Mood.neutral,
    rngSeed: "a3f9c0",
    actionSeq: actionSeq,
    serverTime: at,
    config: config,
    name: name,
  );
}

UserSync profile({int points = 100}) => UserSync(
  id: "user-1",
  email: "test@kaucjusz.pl",
  nickname: "Tester",
  region: "Zachodniopomorskie",
  currentPoints: points,
  lifetimePoints: points,
  currentStreak: 0,
  photoUrl: null,
);

class _FakeAuth extends FirebaseAuthPlatform {
  _FakeAuth() : super();

  late final UserPlatform _user = _FakeUser(this);

  @override
  FirebaseAuthPlatform delegateFor({required FirebaseApp app}) => this;

  @override
  FirebaseAuthPlatform setInitialValues({
    InternalUserDetails? currentUser,
    String? languageCode,
  }) => this;

  @override
  UserPlatform? get currentUser => _user;

  @override
  set currentUser(UserPlatform? userPlatform) {}

  @override
  Future<UserCredentialPlatform> signInWithCredential(
    AuthCredential credential,
  ) async {
    signInCredential = credential;
    if (signInError != null) throw signInError!;
    return _FakeUserCredential(this, _user);
  }
}

/// The last credential sent to Firebase.
AuthCredential? signInCredential;

/// When set, Firebase rejects the next logins with this error.
FirebaseAuthException? signInError;

class _FakeUserCredential extends UserCredentialPlatform {
  _FakeUserCredential(FirebaseAuthPlatform auth, UserPlatform user)
    : super(auth: auth, user: user);
}

class _FakeMultiFactor extends MultiFactorPlatform {
  _FakeMultiFactor(super.auth);
}

class _FakeUser extends UserPlatform {
  _FakeUser(FirebaseAuthPlatform auth)
    : super(
        auth,
        _FakeMultiFactor(auth),
        InternalUserDetails(
          userInfo: InternalUserInfo(
            uid: "user-1",
            email: "test@kaucjusz.pl",
            displayName: "Tester",
            isAnonymous: false,
            isEmailVerified: true,
          ),
          providerData: [],
        ),
      );

  @override
  Future<String?> getIdToken(bool forceRefresh) async => "test-token";
}

/// Signs in a fake Firebase user and clears everything stored on the phone.
Future<void> setUpApp() async {
  TestWidgetsFlutterBinding.ensureInitialized();
  setupFirebaseCoreMocks();
  FirebaseAuthPlatform.instance = _FakeAuth();
  if (Firebase.apps.isEmpty) await Firebase.initializeApp();

  SharedPreferences.setMockInitialValues({});
  await PetStorageService.init();
  await RecentSearchService.init();
  await ThemeService.init();
  UserService().profile = null;
  KaucjuszService().clear();
  signInCredential = null;
  signInError = null;
}

typedef Handler = FutureOr<http.Response> Function(http.Request request);

http.Response json(Object? body, [int status = 200]) => http.Response.bytes(
  utf8.encode(jsonEncode(body)),
  status,
  headers: {"content-type": "application/json; charset=utf-8"},
);

Never offline() => throw http.ClientException("Brak sieci");

/// Runs [body] with every HTTP request answered by [handler].
Future<void> withServer(Handler handler, Future<void> Function() body) =>
    http.runWithClient(body, () => MockClient((r) async => handler(r)));

void mockChannel(
  String name,
  Future<Object?>? Function(MethodCall call) handler,
) {
  TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
      .setMockMethodCallHandler(MethodChannel(name), handler);
}

/// The size of a common phone, in logical pixels.
void usePhoneScreen(WidgetTester tester) {
  tester.view.physicalSize = const Size(390, 844) * 3;
  tester.view.devicePixelRatio = 3;
  addTearDown(tester.view.reset);
}

/// The default test font draws every letter as a wide square, so layout checks
/// need the font used on phones. It ships with the Flutter SDK.
Future<void> loadPhoneFont() async {
  final root = Platform.environment["FLUTTER_ROOT"];
  final folder = "$root/bin/cache/artifacts/material_fonts";
  final loader = FontLoader("Roboto");
  for (final style in ["Regular", "Medium"]) {
    final bytes = File("$folder/Roboto-$style.ttf").readAsBytesSync();
    loader.addFont(Future.value(ByteData.sublistView(bytes)));
  }
  await loader.load();
}
