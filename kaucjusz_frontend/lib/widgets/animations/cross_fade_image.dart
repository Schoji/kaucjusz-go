import 'package:flutter/material.dart';

/// Shows the asset image at [assetPath] and cross-fades to the new picture
/// whenever the path changes, instead of swapping it in one frame.
/// Fills the box it is given, like an [Image.asset] with tight constraints.
class CrossFadeImage extends StatelessWidget {
  const CrossFadeImage({
    super.key,
    required this.assetPath,
    this.duration = const Duration(milliseconds: 300),
  });

  final String assetPath;
  final Duration duration;

  @override
  Widget build(BuildContext context) {
    final animate = !MediaQuery.disableAnimationsOf(context);

    return AnimatedSwitcher(
      duration: animate ? duration : Duration.zero,
      layoutBuilder: (currentChild, previousChildren) => Stack(
        fit: StackFit.expand,
        children: [...previousChildren, ?currentChild],
      ),
      child: Image.asset(
        assetPath,
        key: ValueKey(assetPath),
        gaplessPlayback: true,
      ),
    );
  }
}
