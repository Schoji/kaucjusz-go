import 'package:flutter/material.dart';

/// A squash-and-stretch "gulp": [child] squashes down, stretches up and
/// springs back to its normal shape every time [trigger] changes. The
/// bottom edge stays in place, so a character keeps its feet on the ground.
class Gulp extends StatefulWidget {
  const Gulp({
    super.key,
    required this.trigger,
    required this.child,
    this.duration = const Duration(milliseconds: 650),
  });

  /// Change this value (e.g. increment a counter) to start a gulp.
  final int trigger;
  final Widget child;
  final Duration duration;

  @override
  State<Gulp> createState() => _GulpState();
}

class _GulpState extends State<Gulp> with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: widget.duration,
  );

  // Height: squash, stretch, then settle with a little wobble.
  late final Animation<double> scaleY = TweenSequence<double>([
    TweenSequenceItem(
      tween: Tween(begin: 1.0, end: 0.86).chain(CurveTween(curve: Curves.easeOut)),
      weight: 25,
    ),
    TweenSequenceItem(
      tween: Tween(begin: 0.86, end: 1.08).chain(CurveTween(curve: Curves.easeOut)),
      weight: 30,
    ),
    TweenSequenceItem(
      tween: Tween(begin: 1.08, end: 1.0).chain(CurveTween(curve: Curves.elasticOut)),
      weight: 45,
    ),
  ]).animate(controller);

  // Width moves the opposite way, so the volume looks preserved.
  late final Animation<double> scaleX = TweenSequence<double>([
    TweenSequenceItem(
      tween: Tween(begin: 1.0, end: 1.10).chain(CurveTween(curve: Curves.easeOut)),
      weight: 25,
    ),
    TweenSequenceItem(
      tween: Tween(begin: 1.10, end: 0.95).chain(CurveTween(curve: Curves.easeOut)),
      weight: 30,
    ),
    TweenSequenceItem(
      tween: Tween(begin: 0.95, end: 1.0).chain(CurveTween(curve: Curves.elasticOut)),
      weight: 45,
    ),
  ]).animate(controller);

  @override
  void didUpdateWidget(covariant Gulp oldWidget) {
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
        return Transform(
          alignment: Alignment.bottomCenter,
          transform: Matrix4.diagonal3Values(scaleX.value, scaleY.value, 1),
          child: child,
        );
      },
      child: widget.child,
    );
  }
}
