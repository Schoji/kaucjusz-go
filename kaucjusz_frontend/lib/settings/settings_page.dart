import 'package:flutter/material.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:kaucjusz_go/service/theme_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/settings/widgets/settings_button.dart';
import 'package:kaucjusz_go/settings/widgets/settings_section.dart';
import 'package:kaucjusz_go/settings/widgets/settings_tile.dart';
import 'package:kaucjusz_go/widgets/user_avatar.dart';
import 'package:package_info_plus/package_info_plus.dart';

Future<String> getVersion() async {
  final PackageInfo info = await PackageInfo.fromPlatform();
  return "${info.version}+${info.buildNumber}";
}

class SettingsPage extends StatelessWidget {
  const SettingsPage({super.key});

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    Future<void> handleLogout() async {
      final logout = await showDialog<bool>(
        context: context,
        builder: (context) {
          return AlertDialog(
            title: Text("Potwierdź wylogowanie"),
            content: Text(
              "Czy jesteś pewien, że chcesz się wylogować?",
              style: t.textTheme.bodyMedium,
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: Text("Anuluj"),
              ),
              TextButton(
                onPressed: () => Navigator.pop(context, true),
                child: Text(
                  "Wyloguj",
                  style: t.textTheme.labelLarge?.copyWith(
                    color: t.colorScheme.error,
                  ),
                ),
              ),
            ],
          );
        },
      );
      if (logout == null || logout == false) return;

      await AuthService().signOut();
      if (!context.mounted) return;
      Navigator.of(context).popUntil((route) => route.isFirst);
    }

    Future<void> handleTheme() async {
      ThemeMode value = ThemeService().mode;
      final theme = await showDialog<ThemeMode>(
        context: context,
        builder: (context) {
          return StatefulBuilder(
            builder: (context, setDialogState) => AlertDialog(
              title: Text("Wybierz motyw aplikacji"),
              content: RadioGroup(
                groupValue: value,
                onChanged: (ThemeMode? newValue) {
                  if (newValue == null) return;
                  setDialogState(() {
                    value = newValue;
                  });
                },
                child: Column(
                  mainAxisSize: .min,
                  children: [
                    RadioListTile<ThemeMode>(
                      value: .light,
                      title: Text("Jasny"),
                    ),
                    RadioListTile<ThemeMode>(
                      value: .dark,
                      title: Text("Ciemny"),
                    ),
                    RadioListTile<ThemeMode>(
                      value: .system,
                      title: Text("Systemowy"),
                    ),
                  ],
                ),
              ),
              actions: [
                TextButton(
                  onPressed: () => Navigator.pop(context),
                  child: Text("Anuluj"),
                ),
                TextButton(
                  onPressed: () => Navigator.pop(context, value),
                  child: Text("Zastosuj"),
                ),
              ],
            ),
          );
        },
      );
      if (theme != null) ThemeService().setMode(theme);
    }

    return Scaffold(
      appBar: AppBar(title: Text("Ustawienia"), centerTitle: false),
      body: SingleChildScrollView(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 20),
          child: Column(
            children: [
              SettingsSection(
                children: [
                  SettingsTile(
                    padding: .symmetric(vertical: 16, horizontal: 20),
                    child: Row(
                      spacing: 16,
                      children: [
                        Container(
                          padding: const EdgeInsets.all(4),
                          decoration: BoxDecoration(
                            shape: BoxShape.circle,
                            border: Border.all(
                              color: t.colorScheme.primary,
                              width: 2,
                            ),
                          ),
                          child: UserAvatar(
                            radius: 26,
                            photoUrl: UserService().profile?.photoUrl,
                          ),
                        ),
                        Expanded(
                          child: ListenableBuilder(
                            listenable: UserService(),
                            builder: (context, child) {
                              return Column(
                                spacing: 2,
                                crossAxisAlignment: .start,
                                children: [
                                  Text(
                                    UserService().profile?.nickname ??
                                        "Użytkownik",
                                    style: t.textTheme.titleLarge,
                                    maxLines: 1,
                                    overflow: .ellipsis,
                                  ),
                                  Text(
                                    UserService().profile?.email ?? "Email",
                                    style: t.textTheme.bodyMedium?.copyWith(
                                      color: t.colorScheme.onSurfaceVariant,
                                    ),
                                    overflow: .ellipsis,
                                    maxLines: 1,
                                  ),
                                ],
                              );
                            },
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
              SettingsSection(
                name: "Ogólne",
                children: [
                  SettingsButton(
                    title: "Motyw",
                    description: switch (ThemeService().mode) {
                      .light => "Jasny",
                      .dark => "Ciemny",
                      .system => "Systemowy",
                    },
                    onTap: handleTheme,
                  ),
                ],
              ),
              FutureBuilder(
                future: getVersion(),
                builder: (context, snapshot) {
                  if (snapshot.connectionState == .waiting) {
                    return Center(child: CircularProgressIndicator());
                  }
                  final data = snapshot.data;
                  if (data == null) {
                    debugPrint("lol");
                    return Text("Coś nie pykło w wersji");
                  }
                  return SettingsSection(
                    name: "Informacje",
                    children: [
                      SettingsButton(
                        title: "O aplikacji",
                        description: "Wersja $data",
                        onTap: () => showAboutDialog(
                          context: context,
                          applicationName: "Kaucjusz Go",
                          applicationVersion: data,
                          children: [
                            Text("Piotr Wittig"),
                            Text("Mikołaj Mołodecki"),
                            Text("Feliks Łubiński"),
                            Text("Patryk Piaścik"),
                          ],
                        ),
                      ),
                    ],
                  );
                },
              ),
              SettingsSection(
                name: "Profil",
                children: [
                  SettingsButton(
                    title: "Wyloguj",
                    isDestructive: true,
                    onTap: handleLogout,
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
