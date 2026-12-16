import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:kaucjusz_go/models/receipt_scan.dart';
import 'package:kaucjusz_go/widgets/theme_extensions.dart';

enum ReceiptSheetStatus { success, failure, waiting }

class ReceiptBottomSheet extends StatelessWidget {
  const ReceiptBottomSheet({super.key, required this.status, this.scan});

  final ReceiptScan? scan;

  final ReceiptSheetStatus
  status; // decides whether successfull modal is displayed or not

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    if (status == .waiting) {
      return const Padding(
        padding: EdgeInsets.symmetric(vertical: 48),
        child: Center(heightFactor: 1, child: CircularProgressIndicator()),
      );
    }
    return SizedBox(
      width: double.infinity,
      child: Padding(
        padding: const EdgeInsets.only(bottom: 32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.center,
          spacing: 4,
          children: [
            Text(
              status == ReceiptSheetStatus.success
                  ? "Paragon zeskanowany!"
                  : "Spróbuj ponownie",
              style: t.textTheme.headlineSmallEmphasized,
            ),
            SizedBox(
              width: 260,
              child: Text(
                status == ReceiptSheetStatus.success
                    ? "${scan?.bottlesCount} opakowań • ${scan?.depositAmount?.toStringAsFixed(2)} zł kaucji"
                    : "Nie udało się zeskanować paragonu. Sprawdź czy jest dobrze oświetlony i czy mieści się w kadrze.",
                style: t.textTheme.labelLarge,
                textAlign: TextAlign.center,
              ),
            ),
            if (status == ReceiptSheetStatus.success)
              SizedBox(
                width: 141,
                height: 141,
                child: Container(
                  decoration: ShapeDecoration(
                    color: t.colorScheme.primaryContainer,
                    shape: StarBorder(
                      points: 8,
                      innerRadiusRatio: 0.8,
                      pointRounding: 0.3,
                      valleyRounding: 0.2,
                    ),
                  ),
                  child: Center(
                    child: FittedBox(
                      fit: BoxFit.scaleDown,
                      child: Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 20),
                        child: Text(
                          "+${scan?.pointsAwarded} pkt",
                          style: t.textTheme.headlineLargeEmphasized,
                        ),
                      ),
                    ),
                  ),
                ),
              ),
            SvgPicture.asset(
              status == ReceiptSheetStatus.success
                  ? "assets/happy.svg"
                  : "assets/sad_bottle.svg",
              semanticsLabel: 'My SVG Image',
              height: 100,
              width: 150,
            ),
          ],
        ),
      ),
    );
  }
}
