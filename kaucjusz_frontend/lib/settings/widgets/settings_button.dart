import 'package:flutter/material.dart';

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
    return SizedBox(
      width: double.infinity,
      child: Material(
        color: t.colorScheme.surfaceContainer,
        clipBehavior: Clip.antiAlias,
        shape: RoundedRectangleBorder(borderRadius: .circular(4)),

        child: InkWell(
          onTap: onTap,
          child: Padding(
            padding: const .symmetric(vertical: 20, horizontal: 16),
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
          ),
        ),
      ),
    );
  }
}
