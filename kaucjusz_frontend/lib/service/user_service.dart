import 'dart:math';

import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/user_sync.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:kaucjusz_go/service/database_service.dart';

class UserService extends ChangeNotifier {
  static final _userService = UserService._internal();

  UserSync? profile;

  factory UserService() {
    return _userService;
  }

  User get firebaseUser => AuthService().currentUser!;

  Future<void> load() async {
    final user = AuthService().currentUser;

    if (user == null) return;

    profile = await DatabaseService().syncUser(
      user.displayName ??
          user.email?.split("@")[0] ??
          "Kaucjusz ${Random().nextInt(10000)}",
      "Szczecin",
    ); // TODO
    notifyListeners();
  }

  void clear() {
    profile = null;
    notifyListeners();
  }

  UserService._internal();
}
