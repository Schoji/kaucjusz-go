import 'package:flutter/material.dart';
import 'package:kaucjusz_go/widgets/animations/animated_count.dart';
import 'package:kaucjusz_go/widgets/green_badge.dart';

class WalletBadge extends StatelessWidget {
  const WalletBadge({super.key, required this.points});

  final int points;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return GreenBadge(
      children: [
        Icon(Icons.wallet_outlined, size: 24),
        AnimatedCount(
          value: points,
          suffix: " pkt",
          style: t.textTheme.titleMedium,
        ),
      ],
    );
  }
}
