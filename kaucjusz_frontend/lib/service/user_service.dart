import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/models/user_sync.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/pet_storage.dart';

class UserService extends ChangeNotifier {
  static final _userService = UserService._internal();

  UserSync? profile;

  factory UserService() {
    return _userService;
  }

  User get firebaseUser => AuthService().currentUser!;

  Future<void> load() async {
    final localProfile = PetStorageService().getProfile();
    if (localProfile != null) {
      profile = localProfile;
      notifyListeners();
    }

    final user = AuthService().currentUser;

    if (user == null) return;

    final fetched = await DatabaseService().syncUser();
    profile = fetched;
    PetStorageService().setProfile(fetched);

    notifyListeners();
  }

  void updateBalance(PetBalance balance) {
    final newProfile = profile?.copyWith(
      currentPoints: balance.currentPoints,
      lifetimePoints: balance.lifetimePoints,
    );

    profile = newProfile;
    if (newProfile != null) {
      PetStorageService().setProfile(newProfile);
    }

    notifyListeners();
  }

  Future<void> register(String nickname, String region) async {
    final fetched = await DatabaseService().register(nickname, region);

    profile = fetched;
    PetStorageService().setProfile(fetched);

    notifyListeners();
  }

  void clear() {
    profile = null;
    PetStorageService().clear();
    notifyListeners();
  }

  UserService._internal();
}
