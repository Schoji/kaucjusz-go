import 'package:flutter/material.dart';

/// Shows [value] as text and counts up or down to the new number whenever
/// it changes (e.g. 600 → 580 pkt), instead of jumping.
class AnimatedCount extends StatelessWidget {
  const AnimatedCount({
    super.key,
    required this.value,
    this.suffix = '',
    this.style,
    this.duration = const Duration(milliseconds: 500),
  });

  final int value;

  /// Text shown after the number, e.g. " pkt".
  final String suffix;
  final TextStyle? style;
  final Duration duration;

  @override
  Widget build(BuildContext context) {
    final animate = !MediaQuery.disableAnimationsOf(context);
    // Equal-width digits, so the text does not jitter while counting.
    final textStyle = (style ?? const TextStyle()).copyWith(
      fontFeatures: const [FontFeature.tabularFigures()],
    );

    // `begin` is only used on the first build, so the number appears
    // without counting; later changes count from the shown number.
    return TweenAnimationBuilder<double>(
      tween: Tween(begin: value.toDouble(), end: value.toDouble()),
      duration: animate ? duration : Duration.zero,
      curve: Curves.easeOutCubic,
      builder: (context, animatedValue, _) {
        return Text('${animatedValue.round()}$suffix', style: textStyle);
      },
    );
  }
}
