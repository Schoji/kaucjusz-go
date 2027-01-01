import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/pet/pet_page.dart';
import 'package:kaucjusz_go/pet/widgets/kaucjusz_sprites.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/widgets/navigation_bar.dart';

import 'support.dart';

void main() {
  setUpAll(loadPhoneFont);
  setUp(setUpApp);

  testWidgets("the pet screen shows level, progress, hunger and mood", (
    tester,
  ) async {
    usePhoneScreen(tester);
    mockChannel("dev.fluttercommunity.plus/sensors/method", (_) async => null);
    KaucjuszService().state = petState(
      experience: 40,
      lastInteractionAt: DateTime.now().toUtc(),
    );
    UserService().profile = profile(points: 100);

    await tester.pumpWidget(const MaterialApp(home: Scaffold(body: PetPage())));
    await tester.pump(const Duration(seconds: 1));

    expect(find.text("Kaucjusz"), findsOneWidget);
    expect(find.text("1 LVL"), findsOneWidget);
    expect(find.text("40/100 XP"), findsOneWidget);
    expect(find.text("Najedzenie"), findsOneWidget);
    expect(find.text("Zabawa"), findsOneWidget);

    await tester.pumpWidget(const SizedBox());
    KaucjuszService().clear();
  });

  test("the pet grows with its level and every stage has its pictures", () {
    Age ageAt(int level) {
      KaucjuszService().state = petState().copyWith(level: level);
      return KaucjuszService().age;
    }

    expect([1, 4].map(ageAt), everyElement(Age.baby));
    expect([5, 9].map(ageAt), everyElement(Age.junior));
    expect([10, 50].map(ageAt), everyElement(Age.adult));
    KaucjuszService().clear();

    for (final age in Age.values) {
      for (final path in KaucjuszSprites.allPaths(age)) {
        expect(File(path).existsSync(), isTrue, reason: path);
      }
    }
  });

  testWidgets("a new pet is drawn as a baby", (tester) async {
    usePhoneScreen(tester);
    mockChannel("dev.fluttercommunity.plus/sensors/method", (_) async => null);
    KaucjuszService().state = petState();
    UserService().profile = profile();

    await tester.pumpWidget(const MaterialApp(home: Scaffold(body: PetPage())));
    await tester.pump(const Duration(seconds: 1));

    final pictures = tester
        .widgetList<Image>(find.byType(Image))
        .map((image) => image.image)
        .whereType<AssetImage>()
        .map((image) => image.assetName);
    expect(pictures, contains(startsWith("assets/kaucjusz_baby/")));
    expect(pictures, isNot(contains(startsWith("assets/kaucjusz_adult/"))));

    await tester.pumpWidget(const SizedBox());
    KaucjuszService().clear();
  });

  testWidgets("every main screen is one tap away in the bottom bar", (
    tester,
  ) async {
    usePhoneScreen(tester);
    final opened = <int>[];
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          bottomNavigationBar: NavBar(selectedIndex: 0, onTap: opened.add),
        ),
      ),
    );

    for (final label in ["Mapa", "Kaucjusz", "Ranking", "Skanuj"]) {
      await tester.tap(find.text(label));
    }

    expect(opened, [0, 1, 2, 3]);
  });
}
