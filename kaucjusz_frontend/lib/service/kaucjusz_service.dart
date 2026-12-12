import 'dart:async';

import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/pet/logic/pet_decay_calculator.dart';
import 'package:kaucjusz_go/pet/logic/pet_feed_simulator.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:uuid/uuid.dart';

const Duration reactionDelay = Duration(seconds: 3);

enum Reaction { happy }

enum Age { baby, junior, adult }

class KaucjuszService extends ChangeNotifier {
  static final _kaucjuszService = KaucjuszService._internal();

  factory KaucjuszService() {
    return _kaucjuszService;
  }

  PetState? state;

  KaucjuszService._internal();

  int get level => state?.level ?? 1;
  int get xp => state?.experience ?? 0;
  int get xpForNextLevel => state?.xpToNextLevel ?? 1;
  int get fullness => _decayed?.hunger ?? 0;
  int get happiness => _decayed?.mood ?? 0;
  ({int hunger, int mood, Mood moodState})? get _decayed {
    final s = state;
    if (s == null) return null;

    return PetDecayCalculator(
      config: s.config,
    ).calculate(s.baseHunger, s.baseMood, s.lastInteractionAt, DateTime.now());
  }

  String name = "Kaucjusz";

  // bool _busy =
  //     false; // określa czy mozna wykonac jakąś animacje czy jest coś co ją blokuje

  Age age = .adult;
  Reaction? reaction;
  Mood get mood => _decayed?.moodState ?? .neutral;

  Timer? _reactionTimer;

  bool _feeding = false;
  Future<RejectedOperationReason?> feed() async {
    final s = state;
    if (s == null || _feeding) return null;
    final points = UserService().profile?.currentPoints ?? 0;
    final lifetimePoints = UserService().profile?.lifetimePoints ?? 0;
    try {
      final now = DateTime.now().toUtc();

      final result = PetFeedSimulator().applyFeed(s, points, now);

      if (result.reason != null) {
        return result.reason;
      } else {
        state = result.newState;
        UserService().updateBalance(
          PetBalance(
            currentPoints: result.newBalance,
            lifetimePoints: lifetimePoints,
          ),
        );
        notifyListeners();
      }

      _feeding = true;

      final action = PetAction(
        operationId: Uuid().v4(),
        actionType: .feed,
        expectedSeq: s.actionSeq,
        clientTimestamp: now,
      );

      final response = await DatabaseService().postPetSync(
        PetSync(actions: [action]),
      );

      state = response.pet;
      notifyListeners();

      UserService().updateBalance(response.balance);
      if (response.rejectedOperations.isNotEmpty) {
        return response.rejectedOperations.first.reason;
      }
      return null;
    } catch (error) {
      state = s;
      UserService().updateBalance(
        PetBalance(currentPoints: points, lifetimePoints: lifetimePoints),
      );
      notifyListeners();
      rethrow;
    } finally {
      _feeding = false;
    }
  }

  void play() {
    _changeReaction(.happy);
  }

  void _changeReaction(Reaction newReaction) {
    _reactionTimer?.cancel();

    reaction = newReaction;
    notifyListeners();
    _reactionTimer = Timer(reactionDelay, () {
      reaction = null;
      notifyListeners();
    });
  }

  Timer? _decayTimer;

  Future<void> refresh() async {
    state = await DatabaseService().getPet();
    notifyListeners();
    _decayTimer ??= Timer.periodic(
      Duration(minutes: 1),
      (_) => notifyListeners(),
    );
  }
}
