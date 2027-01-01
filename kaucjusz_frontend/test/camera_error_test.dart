import 'package:camera/camera.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/receipt/widgets/camera_error_view.dart';

void main() {
  late List<String> taps;

  Future<void> show(WidgetTester tester, Object error) async {
    taps = [];
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: CameraErrorView(
            error: error,
            onOpenSettings: () => taps.add("settings"),
            onRetry: () => taps.add("retry"),
          ),
        ),
      ),
    );
  }

  testWidgets("a denied camera leads to the settings", (tester) async {
    await show(tester, CameraException("CameraAccessDenied", "denied"));

    expect(find.textContaining("CameraException"), findsNothing);
    await tester.tap(find.text("Otwórz ustawienia"));
    expect(taps, ["settings"]);
  });

  testWidgets("another camera error can be retried", (tester) async {
    await show(tester, Exception("No camera"));

    expect(find.textContaining("Exception"), findsNothing);
    await tester.tap(find.text("Spróbuj ponownie"));
    expect(taps, ["retry"]);
  });
}
