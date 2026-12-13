import 'package:flutter/material.dart';

/// A rounded [LinearProgressIndicator] that glides to its new [value]
/// instead of jumping. On first build it fills up from zero.
///
/// Pass [cycle] (e.g. the pet's level) to make a rollover look right: when
/// [cycle] grows, the bar first fills to the end, then starts again from
/// zero and glides to the new [value], instead of sliding backwards.
class AnimatedProgressBar extends StatefulWidget {
  const AnimatedProgressBar({
    super.key,
    required this.value,
    this.cycle,
    this.minHeight = 10,
    this.color,
    this.backgroundColor,
    this.duration = const Duration(milliseconds: 600),
  });

  /// Progress between 0 and 1. Values outside are clamped.
  final double value;

  /// Optional counter whose increase means "the bar rolled over".
  /// `null` while unknown, so the first real value is not a rollover.
  final int? cycle;
  final double minHeight;
  final Color? color;
  final Color? backgroundColor;
  final Duration duration;

  @override
  State<AnimatedProgressBar> createState() => _AnimatedProgressBarState();
}

class _AnimatedProgressBarState extends State<AnimatedProgressBar>
    with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(vsync: this);
  late final CurvedAnimation curve = CurvedAnimation(
    parent: controller,
    curve: Curves.easeOutCubic,
  );

  double _from = 0;
  double _to = 0;

  double get _target {
    final v = widget.value;
    return v.isFinite ? v.clamp(0.0, 1.0) : 0.0;
  }

  double get _shown => _from + (_to - _from) * curve.value;

  bool get _animate => !MediaQuery.disableAnimationsOf(context);

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    // First build only: fill up from zero.
    if (_to == 0 && _from == 0 && controller.value == 0) {
      _glideTo(_target, widget.duration);
    }
  }

  @override
  void didUpdateWidget(covariant AnimatedProgressBar oldWidget) {
    super.didUpdateWidget(oldWidget);
    final before = oldWidget.cycle;
    final now = widget.cycle;
    final rolledOver = before != null && now != null && now > before;

    if (rolledOver && _animate) {
      final target = _target;
      _glideTo(1, widget.duration * 0.6).then((_) {
        if (!mounted) return;
        _from = 0;
        _to = 0;
        controller.value = 0;
        _glideTo(target, widget.duration);
      });
    } else if (_target != _to) {
      _glideTo(_target, widget.duration);
    }
  }

  TickerFuture _glideTo(double target, Duration duration) {
    _from = _shown;
    _to = target;
    if (!_animate) {
      controller.value = 1;
      return TickerFuture.complete();
    }
    controller.duration = duration;
    return controller.forward(from: 0);
  }

  @override
  void dispose() {
    curve.dispose();
    controller.dispose();

    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: controller,
      builder: (context, _) {
        return LinearProgressIndicator(
          value: _shown,
          minHeight: widget.minHeight,
          borderRadius: BorderRadius.circular(1000),
          color: widget.color,
          backgroundColor: widget.backgroundColor,
        );
      },
    );
  }
}
