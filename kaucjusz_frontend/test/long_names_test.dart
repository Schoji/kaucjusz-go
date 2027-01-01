import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/pet/pet_page.dart';
import 'package:kaucjusz_go/rank/rank_page.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';

import 'support.dart';

const _longNick = "Bardzo Dlugi Nick Gracza Ktory Nie Miesci Sie Na Podium";

Map<String, Object?> _entry(int rank) => {
  "rank": rank,
  "userId": "user-$rank",
  "nickname": _longNick,
  "region": "Zachodniopomorskie",
  "level": 10 - rank,
  "experience": 0,
  "photoUrl": null,
};

// A layout that does not fit throws an overflow error, which fails the test.
void main() {
  setUpAll(loadPhoneFont);
  setUp(setUpApp);

  testWidgets("long nicks stay in one line in the ranking", (tester) async {
    usePhoneScreen(tester);
    await withServer(
      (_) => json({
        "leaderboard": {
          "items": [for (var rank = 1; rank <= 5; rank++) _entry(rank)],
          "hasNext": false,
        },
        "currentUser": _entry(4),
      }),
      () async {
        await tester.pumpWidget(
          const MaterialApp(home: Scaffold(body: RankPage(isActive: true))),
        );
        await tester.pump(const Duration(seconds: 1));
        await tester.pump();

        final nicks = find.text(_longNick);
        expect(nicks, findsNWidgets(5));
        for (final element in nicks.evaluate()) {
          expect(element.size!.height, lessThan(30));
        }
      },
    );
  });

  testWidgets("a ranking error can be retried", (tester) async {
    await withServer((_) => json({}, 500), () async {
      await tester.pumpWidget(
        const MaterialApp(home: Scaffold(body: RankPage(isActive: true))),
      );
      await tester.pump(const Duration(seconds: 1));
      await tester.pump();

      expect(find.text("Nie udało się pobrać rankingu"), findsOneWidget);
      expect(find.text("Spróbuj ponownie"), findsOneWidget);
      expect(find.textContaining("500"), findsNothing);
    });
  });

  testWidgets("a long pet name keeps the level and points on the screen", (
    tester,
  ) async {
    usePhoneScreen(tester);
    mockChannel("dev.fluttercommunity.plus/sensors/method", (_) async => null);
    KaucjuszService().state = petState(name: "W" * 50);
    UserService().profile = profile(points: 12345);

    await tester.pumpWidget(const MaterialApp(home: Scaffold(body: PetPage())));
    await tester.pump(const Duration(seconds: 1));

    expect(tester.getSize(find.text("W" * 50)).height, lessThan(40));
    expect(tester.getRect(find.text("1 LVL")).right, lessThan(390));
    expect(tester.getRect(find.textContaining("12345")).right, lessThan(390));

    await tester.pumpWidget(const SizedBox());
    KaucjuszService().clear();
  });
}
