import 'package:flutter/material.dart';

class GreenBadge extends StatelessWidget {
  const GreenBadge({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Container(
      padding: .symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        borderRadius: .circular(100),
        color: t.colorScheme.secondaryContainer,
      ),
      child: Row(spacing: 4, children: children),
    );
  }
}
