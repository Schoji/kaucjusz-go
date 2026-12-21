import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:kaucjusz_go/login/login_page.dart';
import 'package:kaucjusz_go/profile_gate.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:kaucjusz_go/service/pet_storage.dart';
import 'package:kaucjusz_go/service/recent_search_service.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'package:kaucjusz_go/service/theme_service.dart';
import 'firebase_options.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setPreferredOrientations([DeviceOrientation.portraitUp]);
  await Firebase.initializeApp(options: DefaultFirebaseOptions.currentPlatform);
  // google_sign_in requires initialize() exactly once, before any other call.
  await GoogleSignIn.instance.initialize();
  await RecentSearchService.init();
  await PetStorageService.init();
  await ThemeService.init();
  runApp(const MainApp());
}

ThemeData buildTheme(Brightness brightness) {
  final scheme = ColorScheme.fromSeed(
    seedColor: Color(0xFF376A3E),
    brightness: brightness,
  );
  final base = ThemeData(colorScheme: scheme);

  return ThemeData(
    colorScheme: scheme,
    appBarTheme: AppBarThemeData(
      backgroundColor: scheme.surface,
      scrolledUnderElevation: 0,
    ),
    snackBarTheme: SnackBarThemeData(
      behavior: .floating,
      backgroundColor: scheme.surfaceContainerHighest,
      contentTextStyle: base.textTheme.bodyMedium?.copyWith(
        color: scheme.onSurface,
      ),
      actionTextColor: scheme.primary,
      shape: RoundedRectangleBorder(borderRadius: .circular(16)),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        side: BorderSide(color: scheme.outlineVariant),
        minimumSize: Size.fromHeight(56),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
        textStyle: base.textTheme.titleMedium,
        foregroundColor: scheme.onSurfaceVariant,
        padding: EdgeInsets.symmetric(horizontal: 24, vertical: 16),
      ),
    ),
  );
}

class MainApp extends StatefulWidget {
  const MainApp({super.key});

  @override
  State<MainApp> createState() => _MainAppState();
}

class _MainAppState extends State<MainApp> {
  late final _authStream = AuthService().authStateChanges;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: ThemeService(),
      builder: (context, child) => MaterialApp(
        title: "Kaucjusz Go",
        theme: buildTheme(.light),
        darkTheme: buildTheme(.dark),
        themeMode: ThemeService().mode,
        home: StreamBuilder(
          stream: _authStream,
          builder: (context, userSnapshot) {
            if (userSnapshot.connectionState == .waiting) {
              return Scaffold(body: Center(child: CircularProgressIndicator()));
            } else if (userSnapshot.data == null) {
              return LoginPage();
            }
            return ProfileGate(key: ValueKey(userSnapshot.data!.uid));
          },
        ),
      ),
    );
  }
}
