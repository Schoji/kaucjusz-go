import 'package:flutter/material.dart';

class Breathing extends StatefulWidget {
  const Breathing({super.key, required this.child});

  final Widget child;

  @override
  State<Breathing> createState() => _BreathingState();
}

class _BreathingState extends State<Breathing>
    with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 2000),
  )..repeat(reverse: true);

  late final CurvedAnimation curve = CurvedAnimation(
    parent: controller,
    curve: Curves.easeInOut,
  );

  @override
  void dispose() {
    curve.dispose();
    controller.dispose();

    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: curve,
      builder: (context, child) {
        final stretch = 1 + 0.03 * curve.value; // 1.00 → 1.03
        final squeeze = 1 - 0.015 * curve.value; // 1.00 → 0.985
        return Transform(
          alignment: Alignment.bottomCenter,
          transform: Matrix4.diagonal3Values(squeeze, stretch, 1),
          child: child,
        );
      },
      child: widget.child,
    );
  }
}
