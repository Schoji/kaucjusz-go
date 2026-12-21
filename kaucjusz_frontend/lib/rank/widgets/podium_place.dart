import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:kaucjusz_go/widgets/theme_extensions.dart';
import 'package:kaucjusz_go/widgets/user_avatar.dart';

class PodiumPlace extends StatelessWidget {
  const PodiumPlace({
    super.key,
    required this.username,
    required this.userLevel,
    required this.place,
    this.photoUrl,
  });

  final String username;
  final int userLevel;
  final int place;
  final String? photoUrl;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    final double widgetHeight = switch (place) {
      1 => 100,
      2 => 75,
      _ => 50,
    };
    final style = switch (place) {
      1 => (
        height: 100.0,
        gradient: t.colorScheme.podiumGoldGradient,
        onColor: t.colorScheme.onPodiumGold,
        ring: t.colorScheme.podiumGoldRing,
      ),
      2 => (
        height: 75.0,
        gradient: t.colorScheme.podiumSilverGradient,
        onColor: t.colorScheme.onPodiumSilver,
        ring: t.colorScheme.podiumSilverRing,
      ),
      _ => (
        height: 50.0,
        gradient: t.colorScheme.podiumBronzeGradient,
        onColor: t.colorScheme.onPodiumBronze,
        ring: t.colorScheme.podiumBronzeRing,
      ),
    };
    return Expanded(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 10),
        child: Column(
          spacing: 4,
          mainAxisAlignment: .end,
          children: [
            if (place == 1)
              Padding(
                padding: const EdgeInsets.only(top: 8),
                child: SvgPicture.asset("assets/korona.svg"),
              ),
            Container(
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                border: .all(color: style.ring, width: 3, strokeAlign: 1.0),
              ),
              child: Padding(
                padding: const EdgeInsets.all(2.0),
                child: photoUrl != null
                    ? UserAvatar(photoUrl: photoUrl, radius: 25)
                    : CircleAvatar(radius: 25, child: Icon(Icons.person)),
              ),
            ),
            Column(
              children: [
                Text(
                  username,
                  style: t.textTheme.bodyMediumEmphasized,
                  maxLines: 1,
                  overflow: .ellipsis,
                  textAlign: .center,
                ),
                Text(
                  "$userLevel LVL",
                  style: t.textTheme.bodyMedium?.copyWith(
                    color: t.colorScheme.onSurfaceVariant,
                  ),
                ),
              ],
            ),

            Container(
              decoration: BoxDecoration(
                borderRadius: BorderRadius.vertical(top: .circular(8)),
                gradient: style.gradient,
              ),
              height: widgetHeight,
              width: double.infinity,
              child: Center(
                child: Text(
                  place.toString(),
                  style: t.textTheme.headlineMediumEmphasized?.copyWith(
                    color: style.onColor,
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
