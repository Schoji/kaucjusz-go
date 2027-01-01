import 'dart:convert';

import 'package:crypto/crypto.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/login/login_page.dart';
import 'package:kaucjusz_go/service/auth_service.dart';

import 'support.dart';

const _facebook = "app.meedu/flutter_facebook_auth";

void main() {
  setUp(setUpApp);

  test("the limited token from iOS signs in with a matching nonce", () async {
    String? sentNonce;
    mockChannel(_facebook, (call) async {
      sentNonce = (call.arguments as Map)["nonce"] as String?;
      return {
        "type": "limited",
        "userId": "fb-1",
        "userName": "Tester",
        "userEmail": null,
        "token": "limited-token",
        "nonce": sentNonce,
      };
    });

    final result = await AuthService().signInWithFacebook();

    expect(result, isNotNull);
    final credential = signInCredential! as OAuthCredential;
    expect(credential.providerId, "facebook.com");
    expect(credential.idToken, "limited-token");
    expect(credential.accessToken, isNull);
    final hash = sha256.convert(utf8.encode(credential.rawNonce!)).toString();
    expect(sentNonce, hash);
  });

  test("the classic token from Android signs in as before", () async {
    mockChannel(
      _facebook,
      (_) async => {
        "type": "classic",
        "userId": "fb-1",
        "token": "classic-token",
        "expires": 0,
        "applicationId": "app",
      },
    );

    expect(await AuthService().signInWithFacebook(), isNotNull);
    final credential = signInCredential! as OAuthCredential;
    expect(credential.providerId, "facebook.com");
    expect(credential.accessToken, "classic-token");
  });

  testWidgets("a failed login shows a message and can be repeated", (
    tester,
  ) async {
    mockChannel(_facebook, (_) async {
      throw PlatformException(code: "FAILED", message: "Brak sieci");
    });
    await tester.pumpWidget(const MaterialApp(home: LoginPage()));

    await tester.tap(find.text("Kontynuuj z Facebook"));
    await tester.pumpAndSettle();

    expect(find.text("Nie udało się zalogować"), findsOneWidget);
    expect(find.text("Kontynuuj z Facebook"), findsOneWidget);
    expect(signInCredential, isNull);
  });

  testWidgets("an email used with Google points to the Google button", (
    tester,
  ) async {
    signInError = FirebaseAuthException(
      code: "account-exists-with-different-credential",
    );
    mockChannel(
      _facebook,
      (_) async => {
        "type": "classic",
        "userId": "fb-1",
        "token": "classic-token",
        "expires": 0,
        "applicationId": "app",
      },
    );
    await tester.pumpWidget(const MaterialApp(home: LoginPage()));

    await tester.tap(find.text("Kontynuuj z Facebook"));
    await tester.pumpAndSettle();

    expect(
      find.text("Masz już konto z tym adresem. Zaloguj się przez Google."),
      findsOneWidget,
    );
  });
}
