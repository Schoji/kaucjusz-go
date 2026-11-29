import 'package:flutter/material.dart';

class FloatingContainer extends StatelessWidget {
  const FloatingContainer({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    return Material(
      elevation: 6,
      shape: RoundedRectangleBorder(borderRadius: .circular(28)),

      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(mainAxisSize: .min, children: children),
      ),
    );
  }
}
