import 'package:flutter/material.dart';

/// A rounded [LinearProgressIndicator] that glides to its new [value]
/// instead of jumping. On first build it fills up from zero.
class AnimatedProgressBar extends StatelessWidget {
  const AnimatedProgressBar({
    super.key,
    required this.value,
    this.minHeight = 10,
    this.color,
    this.backgroundColor,
    this.duration = const Duration(milliseconds: 600),
  });

  /// Progress between 0 and 1. Values outside are clamped.
  final double value;
  final double minHeight;
  final Color? color;
  final Color? backgroundColor;
  final Duration duration;

  @override
  Widget build(BuildContext context) {
    final target = value.isFinite ? value.clamp(0.0, 1.0) : 0.0;
    final animate = !MediaQuery.disableAnimationsOf(context);

    // TweenAnimationBuilder only uses `begin` on the very first build; after
    // that it animates from wherever the bar currently is to the new `end`.
    return TweenAnimationBuilder<double>(
      tween: Tween(begin: animate ? 0 : target, end: target),
      duration: animate ? duration : Duration.zero,
      curve: Curves.easeOutCubic,
      builder: (context, animatedValue, _) {
        return LinearProgressIndicator(
          value: animatedValue,
          minHeight: minHeight,
          borderRadius: BorderRadius.circular(1000),
          color: color,
          backgroundColor: backgroundColor,
        );
      },
    );
  }
}
