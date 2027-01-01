import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/register/register_page.dart';

import 'support.dart';

void main() {
  setUp(setUpApp);

  Future<void> submit(WidgetTester tester, String nick) async {
    await tester.enterText(find.byType(TextFormField), nick);
    await tester.tap(find.text("Dolnośląskie"));
    await tester.pump();
    await tester.tap(find.text("Kontynuuj"));
    await tester.pump(const Duration(seconds: 1));
  }

  testWidgets("a wrong nick is not sent, a correct one creates the account", (
    tester,
  ) async {
    usePhoneScreen(tester);
    final requests = <Object?>[];
    var registered = false;

    await withServer(
      (request) {
        requests.add(jsonDecode(request.body));
        return json(profile(points: 0).toJson(), 201);
      },
      () async {
        await tester.pumpWidget(
          MaterialApp(
            home: RegisterPage(onRegistered: () => registered = true),
          ),
        );

        await submit(tester, "ab");
        expect(find.text("Nick musi mieć co najmniej 3 znaki"), findsOneWidget);
        await submit(tester, "x" * 21);
        expect(find.text("Nick może mieć najwyżej 20 znaków"), findsOneWidget);
        expect(requests, isEmpty);

        await submit(tester, "  Ola  ");
        expect(requests, [
          {"nickname": "Ola", "region": "Dolnośląskie"},
        ]);
        expect(registered, isTrue);
      },
    );
  });
}
