import 'package:flutter/material.dart';

/// Lightly shrinks [child] while it is pressed and springs it back with a
/// small overshoot on release. It only listens to pointer events, so the
/// child's own tap handling (e.g. an IconButton) keeps working.
class PressBounce extends StatefulWidget {
  const PressBounce({super.key, required this.child, this.pressedScale = 0.88});

  final Widget child;

  /// Scale of the child while the finger is down.
  final double pressedScale;

  @override
  State<PressBounce> createState() => _PressBounceState();
}

class _PressBounceState extends State<PressBounce>
    with SingleTickerProviderStateMixin {
  // Unbounded, so the elastic release can overshoot past the resting size.
  late final AnimationController controller = AnimationController.unbounded(
    vsync: this,
  );

  bool get _animationsDisabled => MediaQuery.disableAnimationsOf(context);

  void _press(PointerDownEvent _) {
    if (_animationsDisabled) return;
    controller.animateTo(
      1,
      duration: const Duration(milliseconds: 90),
      curve: Curves.easeOut,
    );
  }

  void _release(PointerEvent _) {
    if (_animationsDisabled) return;
    controller.animateTo(
      0,
      duration: const Duration(milliseconds: 500),
      curve: Curves.elasticOut,
    );
  }

  @override
  void dispose() {
    controller.dispose();

    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Listener(
      onPointerDown: _press,
      onPointerUp: _release,
      onPointerCancel: _release,
      child: AnimatedBuilder(
        animation: controller,
        builder: (context, child) {
          final scale = 1 - (1 - widget.pressedScale) * controller.value;
          return Transform.scale(scale: scale, child: child);
        },
        child: widget.child,
      ),
    );
  }
}
