import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/ranking.dart';

class RankTypeSwitch extends StatelessWidget {
  const RankTypeSwitch({
    super.key,
    required this.onChanged,
    required this.selected,
  });

  final ValueChanged<RankType> onChanged;
  final RankType selected;

  @override
  Widget build(BuildContext context) {
    return Row(
      spacing: 2,
      children: [
        ConnectedButtonSegment(
          buttonType: .left,
          label: "Lokalnie",
          onPressed: () => onChanged(.local),
          isSelected: selected == RankType.local,
        ),
        ConnectedButtonSegment(
          buttonType: .right,
          label: "Globalnie",
          onPressed: () => onChanged(.global),

          isSelected: selected == RankType.global,
        ),
      ],
    );
  }
}

enum ButtonType { left, right }

class ConnectedButtonSegment extends StatelessWidget {
  const ConnectedButtonSegment({
    super.key,
    required this.buttonType,
    required this.label,
    required this.onPressed,
    required this.isSelected,
  });

  final ButtonType buttonType;
  final String label;
  final VoidCallback onPressed;
  final bool isSelected;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);

    final BorderRadius radius = isSelected
        ? BorderRadius.circular(20)
        : switch (buttonType) {
            ButtonType.left => BorderRadius.horizontal(
              left: Radius.circular(20),
              right: Radius.circular(8),
            ),
            ButtonType.right => BorderRadius.horizontal(
              left: Radius.circular(8),
              right: Radius.circular(20),
            ),
          };

    return Expanded(
      child: SizedBox(
        height: 40,

        child: FilledButton(
          onPressed: onPressed,
          style: FilledButton.styleFrom(
            backgroundColor: isSelected
                ? t.colorScheme.secondary
                : t.colorScheme.secondaryContainer,
            foregroundColor: isSelected
                ? t.colorScheme.onSecondary
                : t.colorScheme.onSecondaryContainer,
            shape: RoundedRectangleBorder(borderRadius: radius),
          ),
          child: Text(label),
        ),
      ),
    );
  }
}
