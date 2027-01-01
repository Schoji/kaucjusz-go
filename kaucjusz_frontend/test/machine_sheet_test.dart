import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/map/widgets/draggable_sheet.dart';
import 'package:kaucjusz_go/models/reviews.dart';
import 'package:kaucjusz_go/models/vending_machine.dart';
import 'package:kaucjusz_go/models/vending_machine_details.dart';

import 'support.dart';

void main() {
  setUp(setUpApp);

  final machine = VendingMachine(
    id: "m1",
    name: "Lidl",
    address: "ul. Testowa 1",
    latitude: 53.4285,
    longitude: 14.5528,
    distance: 120,
    averageRating: 4.5,
    photoUrl: null,
    reviewsCount: 1,
    status: MachineStatus.active,
  );

  Future<void> openSheet(
    WidgetTester tester, {
    Future<Reviews>? reviews,
  }) async {
    usePhoneScreen(tester);
    final controller = DraggableScrollableController();
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: DraggableSheet(
            sheetController: controller,
            vendingMachine: machine,
            detailsFuture: Future.value(
              VendingMachineDetails(
                id: "m1",
                openingHours: null,
                reviewsCount: 1,
                averageRating: 4.5,
              ),
            ),
            reviewsFuture: reviews,
          ),
        ),
      ),
    );
    await tester.pump();
    controller.jumpTo(0.92);
    await tester.pump(const Duration(seconds: 1));
    await tester.pump(const Duration(seconds: 1));
  }

  Reviews reviewsFrom(DateTime createdAt) => Reviews(
    totalElements: 1,
    page: 0,
    items: [Review(id: "r1", rating: 5, user: "Ola", createdAt: createdAt)],
  );

  testWidgets("unknown opening hours are not shown as open all day", (
    tester,
  ) async {
    await openSheet(tester, reviews: Future.value(reviewsFrom(DateTime.now())));

    expect(
      find.text("ul. Testowa 1 • 120 m • Godziny otwarcia nieznane"),
      findsOneWidget,
    );
    expect(find.textContaining("całą dobę"), findsNothing);
  });

  testWidgets("a review shows its real age", (tester) async {
    final threeDaysAgo = DateTime.now().subtract(const Duration(days: 3));
    await openSheet(tester, reviews: Future.value(reviewsFrom(threeDaysAgo)));

    expect(find.text("3 dni temu"), findsOneWidget);
  });

  testWidgets("a review error can be retried", (tester) async {
    await openSheet(
      tester,
      reviews: Future<Reviews>.error("HTTP 500")..ignore(),
    );

    expect(find.text("Nie udało się pobrać opinii"), findsOneWidget);
    expect(find.text("Spróbuj ponownie"), findsOneWidget);
    expect(find.textContaining("500"), findsNothing);
  });

  testWidgets("Nawiguj opens the route to the machine", (tester) async {
    final opened = <String>[];
    mockChannel("plugins.flutter.io/url_launcher", (call) async {
      if (call.method == "launch") {
        opened.add((call.arguments as Map)["url"] as String);
      }
      return true;
    });
    await openSheet(tester, reviews: Future.value(reviewsFrom(DateTime.now())));

    await tester.tap(find.text("Nawiguj"));
    await tester.pump();

    expect(opened.single, endsWith("53.4285,14.5528"));
  });
}
