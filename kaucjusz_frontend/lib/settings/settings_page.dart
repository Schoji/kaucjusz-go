import 'package:flutter/material.dart';
import 'package:kaucjusz_go/settings/widgets/settings_button.dart';
import 'package:kaucjusz_go/settings/widgets/settings_section.dart';
import 'package:package_info_plus/package_info_plus.dart';

Future<String> getVersion() async {
  final PackageInfo info = await PackageInfo.fromPlatform();
  return "${info.version}+${info.buildNumber}";
}

class SettingsPage extends StatelessWidget {
  const SettingsPage({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text("Settings")),
      body: SingleChildScrollView(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 20),
          child: Column(
            children: [
              SettingsSection(
                name: "Ogólne",
                children: [
                  SettingsButton(
                    title: "Język",
                    description: 'Polski',
                    onTap: () {
                      showDialog(
                        context: context,
                        builder: (context) {
                          return AlertDialog(
                            title: Text("Wybierz język"),
                            actions: [],
                          );
                        },
                      );
                    },
                  ),
                  SettingsButton(
                    title: "Motyw",
                    description: "Jasny",
                    onTap: () {},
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
                    onTap: () {},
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
