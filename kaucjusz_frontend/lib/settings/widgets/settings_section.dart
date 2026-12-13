import 'package:flutter/material.dart';

class SettingsSection extends StatelessWidget {
  const SettingsSection({super.key, this.name, required this.children});

  final String? name;
  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Column(
      crossAxisAlignment: .start,
      children: [
        if (name != null)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 8, horizontal: 12),
            child: Text(
              name!,
              style: t.textTheme.bodyMedium?.copyWith(
                color: t.colorScheme.primary,
              ),
            ),
          ),
        ClipRRect(
          clipBehavior: .antiAlias,
          borderRadius: .circular(24),
          child: Column(spacing: 2, children: children),
        ),
      ],
    );
  }
}
