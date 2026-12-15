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
    duration: const Duration(milliseconds: 1500),
  )..repeat();

  late final CurvedAnimation curve = CurvedAnimation(
    parent: controller,
    curve: Curves.easeOut,
  );

  late final Animation<double> scale = Tween<double>(
    begin: 1.0,
    end: 2.2,
  ).animate(curve);
  late final Animation<double> opacity = Tween<double>(
    begin: 0.8,
    end: 0,
  ).animate(curve);

  @override
  void dispose() {
    controller.dispose();

    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Stack(
      children: [
        ScaleTransition(
          scale: scale,
          child: FadeTransition(
            opacity: opacity,
            child: Container(
              decoration: BoxDecoration(
                shape: .circle,
                color: const Color(0xFF1A73E8).withValues(alpha: 0.35),
              ),
            ),
          ),
        ),
        Container(
          decoration: BoxDecoration(
            shape: .circle,
            color: const Color(0xFF1A73E8),
            border: Border.all(color: Colors.white, width: 3),
            boxShadow: const [BoxShadow(color: Colors.black38, blurRadius: 4)],
          ),
        ),
      ],
    );
  }
}
