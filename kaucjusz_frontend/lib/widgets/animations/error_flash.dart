import 'dart:math';

import 'package:flutter/material.dart';

/// Signals "that did not work" on a small element such as a badge: every
/// time [trigger] changes, [child] shakes sideways and briefly glows in the
/// error colour.
class ErrorFlash extends StatefulWidget {
  const ErrorFlash({
    super.key,
    required this.trigger,
    required this.child,
    this.color,
    this.borderRadius = const BorderRadius.all(Radius.circular(100)),
    this.distance = 10,
    this.duration = const Duration(milliseconds: 800),
  });

  /// Change this value (e.g. increment a counter) to start the effect.
  final int trigger;
  final Widget child;

  /// Glow colour; defaults to the theme's error colour.
  final Color? color;

  /// Shape of the glow; match the child's own corners.
  final BorderRadius borderRadius;

  /// Largest sideways offset in logical pixels.
  final double distance;
  final Duration duration;

  @override
  State<ErrorFlash> createState() => _ErrorFlashState();
}

class _ErrorFlashState extends State<ErrorFlash>
    with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: widget.duration,
  );

  @override
  void didUpdateWidget(covariant ErrorFlash oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.trigger != oldWidget.trigger &&
        !MediaQuery.disableAnimationsOf(context)) {
      controller.forward(from: 0);
    }
  }

  @override
  void dispose() {
    controller.dispose();

    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final color = widget.color ?? Theme.of(context).colorScheme.error;

    return AnimatedBuilder(
      animation: controller,
      builder: (context, child) {
        final t = controller.value;
        // 0 while idle, then fades from full strength to nothing.
        final strength = controller.isAnimating ? 1 - t : 0.0;
        final dx = sin(t * pi * 6) * strength * widget.distance;
        return Transform.translate(
          offset: Offset(dx, 0),
          child: DecoratedBox(
            // Glow and outline around the element.
            decoration: BoxDecoration(
              borderRadius: widget.borderRadius,
              boxShadow: [
                BoxShadow(
                  color: color.withValues(alpha: 0.9 * strength),
                  blurRadius: 16,
                  spreadRadius: 2,
                ),
              ],
            ),
            child: DecoratedBox(
              // Red wash over the element itself, so it visibly turns red.
              position: DecorationPosition.foreground,
              decoration: BoxDecoration(
                borderRadius: widget.borderRadius,
                color: color.withValues(alpha: 0.45 * strength),
                border: Border.all(
                  color: color.withValues(alpha: strength),
                  width: 2,
                ),
              ),
              child: child,
            ),
          ),
        );
      },
      child: widget.child,
    );
  }
}
