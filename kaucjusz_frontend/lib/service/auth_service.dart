import 'dart:convert';
import 'dart:math';

import 'package:crypto/crypto.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_facebook_auth/flutter_facebook_auth.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';

class AuthService {
  final FirebaseAuth _auth = FirebaseAuth.instance;
  final GoogleSignIn _googleSignIn = GoogleSignIn.instance;

  // Stream to listen to authentication state changes
  Stream<User?> get authStateChanges => _auth.authStateChanges();
  // Get current user
  User? get currentUser => _auth.currentUser;
  // Sign in with Google
  Future<UserCredential?> signInWithGoogle() async {
    try {
      // GoogleSignIn is initialized once in main().
      // Trigger the Google authentication flow
      final GoogleSignInAccount googleUser = await _googleSignIn.authenticate();

      // Obtain authentication details
      final GoogleSignInAuthentication googleAuth = googleUser.authentication;
      // Create a new credential
      final credential = GoogleAuthProvider.credential(
        idToken: googleAuth.idToken,
      );
      // Sign in to Firebase with the credential
      return await _auth.signInWithCredential(credential);
    } catch (e) {
      if (e is GoogleSignInException) {
        print("User odmówił logowania");
      }
      print('Error signing in with Google: $e');
      return null;
    }
  }

  Future<UserCredential?> signInWithFacebook() async {
    try {
      // Facebook puts the hash into its token and Firebase compares it with the
      // raw value, so a stolen token cannot be used again.
      final rawNonce = _randomNonce();
      final LoginResult loginResult = await FacebookAuth.instance.login(
        nonce: sha256.convert(utf8.encode(rawNonce)).toString(),
      );

      if (loginResult.status != LoginStatus.success) {
        print("Facebook login failed ${loginResult.message}");
        return null;
      }
      final accessToken = loginResult.accessToken!;
      // Without the tracking permission iOS returns a limited token, which
      // Firebase accepts only as an ID token with a nonce.
      final OAuthCredential credential = switch (accessToken.type) {
        AccessTokenType.classic => FacebookAuthProvider.credential(
          accessToken.tokenString,
        ),
        AccessTokenType.limited => OAuthProvider(
          "facebook.com",
        ).credential(idToken: accessToken.tokenString, rawNonce: rawNonce),
      };

      return await _auth.signInWithCredential(credential);
    } on FirebaseAuthException catch (e) {
      // The same email already has an account from Google; the login page
      // tells the user which button to use.
      if (e.code == "account-exists-with-different-credential") rethrow;
      print('Error signing in with Facebook: $e');
      return null;
    } catch (e) {
      print('Error signing in with Facebook: $e');
      return null;
    }
  }

  String _randomNonce() {
    final random = Random.secure();
    return base64Url.encode(List.generate(32, (_) => random.nextInt(256)));
  }

  // Sign out
  Future<void> signOut() async {
    await _googleSignIn.signOut();
    await _auth.signOut();

    UserService().clear();
    KaucjuszService().clear();
  }
}
