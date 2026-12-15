import 'package:flutter/material.dart';

/// Celebrates a level up: when [level] grows, [child] pops up, springs back
/// and glows for a moment, and [onLevelUp] is called (e.g. for haptics).
///
/// Pass `null` while the level is not known yet (pet not loaded), so the
/// first real value does not look like a level up.
class LevelUpPop extends StatefulWidget {
  const LevelUpPop({
    super.key,
    required this.level,
    required this.child,
    this.onLevelUp,
    this.glowColor,
    this.duration = const Duration(milliseconds: 900),
  });

  final int? level;
  final Widget child;
  final VoidCallback? onLevelUp;

  /// Colour of the glow; defaults to the theme's primary colour.
  final Color? glowColor;
  final Duration duration;

  @override
  State<LevelUpPop> createState() => _LevelUpPopState();
}

class _LevelUpPopState extends State<LevelUpPop>
    with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: widget.duration,
  );

  late final Animation<double> scale = TweenSequence<double>([
    TweenSequenceItem(
      tween: Tween(begin: 1.0, end: 1.4).chain(CurveTween(curve: Curves.easeOut)),
      weight: 25,
    ),
    TweenSequenceItem(
      tween: Tween(begin: 1.4, end: 1.0).chain(CurveTween(curve: Curves.elasticOut)),
      weight: 75,
    ),
  ]).animate(controller);

  late final Animation<double> glow = TweenSequence<double>([
    TweenSequenceItem(tween: Tween(begin: 0.0, end: 1.0), weight: 20),
    TweenSequenceItem(
      tween: Tween(begin: 1.0, end: 0.0).chain(CurveTween(curve: Curves.easeIn)),
      weight: 80,
    ),
  ]).animate(controller);

  @override
  void didUpdateWidget(covariant LevelUpPop oldWidget) {
    super.didUpdateWidget(oldWidget);
    final before = oldWidget.level;
    final now = widget.level;
    if (before == null || now == null || now <= before) return;

    widget.onLevelUp?.call();
    if (!MediaQuery.disableAnimationsOf(context)) {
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
    final color = widget.glowColor ?? Theme.of(context).colorScheme.primary;

    return AnimatedBuilder(
      animation: controller,
      builder: (context, child) {
        return Transform.scale(
          scale: scale.value,
          child: DecoratedBox(
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(100),
              boxShadow: [
                BoxShadow(
                  color: color.withValues(alpha: 0.8 * glow.value),
                  blurRadius: 18 * glow.value,
                  spreadRadius: 4 * glow.value,
                ),
              ],
            ),
            child: child,
          ),
        );
      },
      child: widget.child,
    );
  }
}
