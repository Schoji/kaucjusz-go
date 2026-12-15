import 'dart:math';

import 'package:flutter/material.dart';

/// Wobbles [child] left and right, pivoting at its bottom edge, every time
/// [trigger] changes. The swing fades out, like a toy that was nudged.
class Wiggle extends StatefulWidget {
  const Wiggle({
    super.key,
    required this.trigger,
    required this.child,
    this.maxAngle = 0.12,
    this.swings = 3,
    this.duration = const Duration(milliseconds: 700),
  });

  /// Change this value (e.g. increment a counter) to start a wiggle.
  final int trigger;
  final Widget child;

  /// Largest tilt in radians (0.12 ≈ 7°).
  final double maxAngle;

  /// How many full left-right swings happen before it settles.
  final int swings;
  final Duration duration;

  @override
  State<Wiggle> createState() => _WiggleState();
}

class _WiggleState extends State<Wiggle> with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: widget.duration,
  );

  @override
  void didUpdateWidget(covariant Wiggle oldWidget) {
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
    return AnimatedBuilder(
      animation: controller,
      builder: (context, child) {
        final t = controller.value;
        final angle =
            sin(t * pi * 2 * widget.swings) * (1 - t) * widget.maxAngle;
        return Transform.rotate(
          angle: angle,
          alignment: Alignment.bottomCenter,
          child: child,
        );
      },
      child: widget.child,
    );
  }
}
