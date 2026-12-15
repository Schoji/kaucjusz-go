import 'package:flutter/material.dart';
import 'package:kaucjusz_go/settings/widgets/settings_tile.dart';

class SettingsButton extends StatelessWidget {
  const SettingsButton({
    super.key,
    required this.title,
    this.description,
    this.onTap,
    this.isDestructive,
  });

  final String title;
  final String? description;
  final VoidCallback? onTap;
  final bool? isDestructive;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return SettingsTile(
      onTap: onTap,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            title,
            style: t.textTheme.titleMedium?.copyWith(
              color: isDestructive == true ? t.colorScheme.error : null,
            ),
          ),
          if (description != null)
            Text(description!, style: t.textTheme.bodyMedium),
        ],
      ),
    );
  }
}
