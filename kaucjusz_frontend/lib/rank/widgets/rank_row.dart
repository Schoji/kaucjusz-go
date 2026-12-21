import 'package:flutter/material.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/widgets/green_badge.dart';
import 'package:kaucjusz_go/widgets/theme_extensions.dart';
import 'package:kaucjusz_go/widgets/user_avatar.dart';

class RankRow extends StatelessWidget {
  const RankRow({
    super.key,
    required this.place,
    required this.username,
    required this.level,
    this.photoUrl,
  }) : isUser = false;

  const RankRow.user({
    super.key,
    required this.place,
    required this.username,
    required this.level,
  }) : isUser = true,
       photoUrl = null;

  final int place;
  final String username;
  final int level;
  final String? photoUrl;

  final bool isUser;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Container(
      decoration: BoxDecoration(
        color: !isUser
            ? t.colorScheme.surfaceContainer
            : t.colorScheme.secondary,
        borderRadius: !isUser ? .circular(4) : .circular(20),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 10, horizontal: 20),
        child: Row(
          spacing: 12,
          children: [
            Text(
              "$place.",
              style: !isUser
                  ? t.textTheme.bodyMedium
                  : t.textTheme.bodyLarge?.copyWith(
                      color: t.colorScheme.onSecondary,
                    ),
            ),
            isUser
                ? UserAvatar(
                    radius: 21,
                    photoUrl: UserService().profile?.photoUrl,
                  )
                : photoUrl != null
                ? UserAvatar(radius: 21, photoUrl: photoUrl)
                : CircleAvatar(radius: 21, child: Icon(Icons.person)),
            Expanded(
              child: Text(
                username,
                maxLines: 1,
                overflow: .ellipsis,
                style: !isUser
                    ? t.textTheme.bodyMedium
                    : t.textTheme.bodyLargeEmphasized?.copyWith(
                        color: t.colorScheme.onSecondary,
                      ),
              ),
            ),
            GreenBadge(
              children: [Text("$level LVL", style: t.textTheme.bodyLarge)],
            ),
          ],
        ),
      ),
    );
  }
}
