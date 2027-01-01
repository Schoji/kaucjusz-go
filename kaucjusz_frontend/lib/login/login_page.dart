import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter/material.dart';
import 'package:flutter_svg/svg.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:kaucjusz_go/widgets/theme_extensions.dart';

class LoginPage extends StatefulWidget {
  const LoginPage({super.key});

  @override
  State<LoginPage> createState() => _LoginPageState();
}

class _LoginPageState extends State<LoginPage> {
  final AuthService auth = AuthService();
  bool _signingIn = false;

  // Shows a spinner while signing in. On success the auth stream in main.dart
  // replaces this page, so the flag is only reset when sign-in fails.
  Future<void> _signIn(Future<UserCredential?> Function() method) async {
    setState(() => _signingIn = true);
    UserCredential? result;
    var message = "Nie udało się zalogować";
    try {
      result = await method();
    } on FirebaseAuthException {
      message = "Masz już konto z tym adresem. Zaloguj się przez Google.";
    }
    if (result == null && mounted) {
      setState(() => _signingIn = false);
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text(message)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(20.0),
          child: Center(
            child: Column(
              children: [
                Expanded(
                  child: Column(
                    spacing: 10,
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      SvgPicture.asset("assets/welcoming.svg", height: 128),
                      Text(
                        "Witaj w Kaucjusz Go!",
                        style: t.textTheme.headlineMediumEmphasized,
                        textAlign: TextAlign.center,
                      ),
                      Text(
                        "Zaloguj się, żeby zapisywać swoje postępy.",
                        style: t.textTheme.titleMedium,
                        textAlign: TextAlign.center,
                      ),
                    ],
                  ),
                ),
                if (_signingIn)
                  const SizedBox(
                    height: 122,
                    child: Center(child: CircularProgressIndicator()),
                  )
                else
                  Column(
                    spacing: 10,
                    children: [
                      SizedBox(
                        width: double.infinity,
                        child: OutlinedButton.icon(
                          onPressed: () => _signIn(auth.signInWithGoogle),
                          icon: SvgPicture.asset(
                            "assets/google.svg",
                            height: 24,
                          ),
                          label: Text("Kontynuuj z Google"),
                        ),
                      ),
                      SizedBox(
                        width: double.infinity,
                        child: OutlinedButton.icon(
                          onPressed: () => _signIn(auth.signInWithFacebook),
                          icon: SvgPicture.asset(
                            "assets/facebook.svg",
                            height: 24,
                          ),
                          label: Text("Kontynuuj z Facebook"),
                        ),
                      ),
                    ],
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
