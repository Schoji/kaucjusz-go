import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:kaucjusz_go/home_shell.dart';
import 'package:kaucjusz_go/login/login_page.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/pet_storage.dart';
import 'package:kaucjusz_go/service/recent_search_service.dart';
import 'package:firebase_core/firebase_core.dart';
import 'firebase_options.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setPreferredOrientations([DeviceOrientation.portraitUp]);
  await Firebase.initializeApp(options: DefaultFirebaseOptions.currentPlatform);
  await RecentSearchService.init();
  await PetStorageService.init();
  final kaucjusz = KaucjuszService();
  // kaucjusz.loop();
  runApp(const MainApp());
}

class MainApp extends StatelessWidget {
  const MainApp({super.key});

  @override
  Widget build(BuildContext context) {
    final auth = AuthService();
    final t = Theme.of(context);
    return MaterialApp(
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: Color(0xFF376A3E)),
        outlinedButtonTheme: OutlinedButtonThemeData(
          style: OutlinedButton.styleFrom(
            minimumSize: Size.fromHeight(56),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(16),
              side: BorderSide(color: t.colorScheme.outlineVariant),
            ),
            textStyle: t.textTheme.titleMedium,
            foregroundColor: t.colorScheme.onSurfaceVariant,
            padding: EdgeInsets.symmetric(horizontal: 24, vertical: 16),
          ),
        ),
      ),
      home: StreamBuilder(
        stream: auth.authStateChanges,
        builder: (context, userSnapshot) {
          if (userSnapshot.connectionState == .waiting) {
            return Scaffold(body: Center(child: CircularProgressIndicator()));
          } else if (userSnapshot.data == null) {
            return LoginPage();
          }
          return HomeShell();
        },
      ),
    );
  }
}
