import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/models/receipt_scan.dart';
import 'package:kaucjusz_go/receipt/widgets/receipt_bottom_sheet.dart';

void main() {
  Future<void> show(WidgetTester tester, ReceiptBottomSheet sheet) =>
      tester.pumpWidget(MaterialApp(home: Scaffold(body: sheet)));

  testWidgets("an accepted receipt shows packages, amount and points", (
    tester,
  ) async {
    final scan = ReceiptScan.fromJson({
      "id": "s1",
      "status": "ZAAKCEPTOWANY",
      "storeName": "Lidl",
      "depositAmount": 7.5,
      "pointsAwarded": 150,
      "scannedAt": "2026-12-31T10:00:00Z",
      "bottlesCount": 15,
    });
    await show(
      tester,
      ReceiptBottomSheet(status: ReceiptSheetStatus.success, scan: scan),
    );

    expect(find.text("15 opakowań • 7.50 zł kaucji"), findsOneWidget);
    expect(find.text("+150 pkt"), findsOneWidget);
  });

  testWidgets("a rejected receipt asks for another photo", (tester) async {
    await show(
      tester,
      const ReceiptBottomSheet(status: ReceiptSheetStatus.failure),
    );

    expect(find.text("Spróbuj ponownie"), findsOneWidget);
    expect(find.textContaining("pkt"), findsNothing);
  });

  test("scanning waits only for unfinished statuses", () {
    expect(ReceiptScanStatus.oczekujacy.isFinal, isFalse);
    expect(ReceiptScanStatus.przetwarzany.isFinal, isFalse);
    expect(ReceiptScanStatus.zaakceptowany.isFinal, isTrue);
    expect(ReceiptScanStatus.doWeryfikacji.isFinal, isTrue);
    expect(ReceiptScanStatus.odrzucony.isFinal, isTrue);
  });
}
