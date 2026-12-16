import 'package:flutter/material.dart';

class UserAvatar extends StatelessWidget {
  const UserAvatar({super.key, this.radius = 16.0, this.photoUrl});

  final double radius;
  final String? photoUrl;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);

    return CircleAvatar(
      radius: radius,
      backgroundColor: t.colorScheme.primary,
      foregroundColor: t.colorScheme.onPrimary,
      backgroundImage: photoUrl != null ? NetworkImage(photoUrl!) : null,
      child: photoUrl == null ? Text("K") : null,
    );
  }
}
