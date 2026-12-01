import 'package:flutter/material.dart';

class UserLocationDot extends StatefulWidget {
  const UserLocationDot({super.key});

  @override
  State<UserLocationDot> createState() => _UserLocationDotState();
}

class _UserLocationDotState extends State<UserLocationDot>
    with SingleTickerProviderStateMixin {
  late final AnimationController controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 500),
  )..repeat(reverse: true);

  late final CurvedAnimation curve = CurvedAnimation(
    parent: controller,
    curve: Curves.easeOut,
  );

  late final Animation<double> scale = Tween<double>(
    begin: 1.2,
    end: 1.4,
  ).animate(curve);
  late final Animation<double> opacity = Tween<double>(
    begin: 1,
    end: 0.8,
  ).animate(curve);

  @override
  void dispose() {
    controller.dispose();

    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Stack(
      children: [
        ScaleTransition(
          scale: scale,
          child: FadeTransition(
            opacity: opacity,
            child: Container(
              decoration: BoxDecoration(
                shape: .circle,
                color: t.colorScheme.primary,
              ),
            ),
          ),
        ),
        Container(
          decoration: BoxDecoration(shape: .circle, color: Colors.white),
        ),
      ],
    );
  }
}
