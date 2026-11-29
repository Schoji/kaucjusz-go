import 'package:flutter/material.dart';
import 'package:kaucjusz_go/service/user_service.dart';

class UserAvatar extends StatelessWidget {
  const UserAvatar({super.key, this.radius = 16.0});

  final double radius;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    final user = UserService();
    return CircleAvatar(
      radius: radius,
      backgroundColor: t.colorScheme.primary,
      foregroundColor: t.colorScheme.onPrimary,
      backgroundImage: user.firebaseUser.photoURL != null
          ? NetworkImage(user.firebaseUser.photoURL!)
          : null,
      child: user.firebaseUser.photoURL == null
          ? Text(user.firebaseUser.displayName?.substring(0, 1) ?? "K")
          : null,
    );
  }
}
