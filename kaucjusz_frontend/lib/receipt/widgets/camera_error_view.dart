import 'package:camera/camera.dart';
import 'package:flutter/material.dart';

const _permissionErrorCodes = {
  "CameraAccessDenied",
  "CameraAccessDeniedWithoutPrompt",
  "CameraAccessRestricted",
};

class CameraErrorView extends StatelessWidget {
  const CameraErrorView({
    super.key,
    required this.error,
    required this.onOpenSettings,
    required this.onRetry,
  });

  final Object? error;
  final VoidCallback onOpenSettings;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    final error = this.error;
    final denied =
        error is CameraException && _permissionErrorCodes.contains(error.code);

    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          spacing: 16,
          children: [
            Icon(
              Icons.no_photography_outlined,
              size: 48,
              color: t.colorScheme.onSurfaceVariant,
            ),
            Text(
              denied
                  ? "Aby zeskanować paragon, zezwól aplikacji na użycie aparatu"
                  : "Nie udało się uruchomić aparatu",
              style: t.textTheme.titleMedium,
              textAlign: TextAlign.center,
            ),
            FilledButton(
              onPressed: denied ? onOpenSettings : onRetry,
              child: Text(denied ? "Otwórz ustawienia" : "Spróbuj ponownie"),
            ),
          ],
        ),
      ),
    );
  }
}
