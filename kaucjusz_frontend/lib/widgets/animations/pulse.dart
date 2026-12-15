import 'dart:math';

import 'package:flutter/material.dart';

/// Draws attention to [child]: every time [trigger] changes it beats
/// (grows and shrinks) a few times, like a hint saying "use me".
class Pulse extends StatefulWidget {
  const Pulse({
    super.key,
    required this.trigger,
    required this.child,
    this.beats = 3,
    this.maxScale = 1.2,
    this.duration = const Duration(milliseconds: 900),
  });

  /// Change this value (e.g. increment a counter) to start the pulse.
  final int trigger;
  final Widget child;

  /// How many times it grows and shrinks.
  final int beats;

  /// Size at the top of each beat.
  final double maxScale;
  final Duration duration;

  @override
  State<Pulse> createState() => _PulseState();
}

class _PulseState extends State<Pulse> with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: widget.duration,
  );

  @override
  void didUpdateWidget(covariant Pulse oldWidget) {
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
        final beat = sin(t * pi * widget.beats).abs();
        final scale = 1 + (widget.maxScale - 1) * beat;
        return Transform.scale(scale: scale, child: child);
      },
      child: widget.child,
    );
  }
}
