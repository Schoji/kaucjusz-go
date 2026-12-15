import 'dart:math';

import 'package:flutter/material.dart';

/// A "no" gesture: slides [child] quickly left and right a few times, each
/// swing smaller than the last, every time [trigger] changes.
class HeadShake extends StatefulWidget {
  const HeadShake({
    super.key,
    required this.trigger,
    required this.child,
    this.distance = 14,
    this.swings = 3,
    this.duration = const Duration(milliseconds: 600),
  });

  /// Change this value (e.g. increment a counter) to start the gesture.
  final int trigger;
  final Widget child;

  /// Largest sideways offset in logical pixels.
  final double distance;

  /// How many full left-right swings happen before it settles.
  final int swings;
  final Duration duration;

  @override
  State<HeadShake> createState() => _HeadShakeState();
}

class _HeadShakeState extends State<HeadShake>
    with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: widget.duration,
  );

  @override
  void didUpdateWidget(covariant HeadShake oldWidget) {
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
        final dx = sin(t * pi * 2 * widget.swings) * (1 - t) * widget.distance;
        return Transform.translate(offset: Offset(dx, 0), child: child);
      },
      child: widget.child,
    );
  }
}
