import 'package:flutter/material.dart';

class StatTile extends StatelessWidget {
  const StatTile({
    super.key,
    required this.iconTile,
    required this.needTitle,
    required this.progressbarState,
    required this.needDescription,
    required this.needSecondaryText,
    required this.iconRotation,
  });

  final Widget iconTile;
  final String needTitle;
  final int progressbarState;
  final String needDescription;
  final String needSecondaryText;
  final double iconRotation;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Row(
      spacing: 16,
      children: [
        Container(
          width: 68,
          height: 68,
          decoration: BoxDecoration(
            color: t.colorScheme.secondaryContainer,
            borderRadius: .circular(16),
          ),
          child: Center(
            child: SizedBox(
              width: 50,
              height: 50,
              child: Transform.rotate(
                angle: iconRotation,
                child: SizedBox(child: iconTile),
              ),
            ),
          ),
        ),
        Expanded(
          child: Column(
            crossAxisAlignment: .start,
            spacing: 8,
            children: [
              Row(
                mainAxisAlignment: .spaceBetween,
                children: [
                  Text(needTitle, style: t.textTheme.bodyLarge),
                  Text(needSecondaryText, style: t.textTheme.bodyMedium),
                ],
              ),
              LinearProgressIndicator(
                value: progressbarState / 100,
                minHeight: 10,
                borderRadius: BorderRadius.circular(1000),
                color: t.colorScheme.onSecondaryContainer,
                backgroundColor: t.colorScheme.secondaryContainer,
              ),
              Text(needDescription, style: t.textTheme.bodyMedium),
            ],
          ),
        ),
      ],
    );
  }
}
