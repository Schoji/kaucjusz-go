import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/pet_state.dart';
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

    profile = await DatabaseService().syncUser();
    notifyListeners();
  }

  void updateBalance(PetBalance balance) {
    profile = profile?.copyWith(
      currentPoints: balance.currentPoints,
      lifetimePoints: balance.lifetimePoints,
    );
    notifyListeners();
  }

  void clear() {
    profile = null;
    notifyListeners();
  }

  UserService._internal();
}
