import 'dart:convert';

import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/models/user_sync.dart';
import 'package:shared_preferences/shared_preferences.dart';

const String petStateKey = "pet_state";
const String profileKey = "user_profile";
const String petActionListKey = "pet_action";

class PetStorageService {
  static late SharedPreferences _prefs;

  static final _petStorageService = PetStorageService._internal();

  factory PetStorageService() {
    return _petStorageService;
  }

  PetStorageService._internal();

  static Future<void> init() async {
    _prefs = await SharedPreferences.getInstance();
  }

  PetState? getPetState() {
    final raw = _prefs.getString(petStateKey);
    if (raw == null) return null;
    try {
      return PetState.fromJson(jsonDecode(raw) as Map<String, dynamic>);
    } catch (error) {
      return null;
    }
  }

  Future<void> setPetState(PetState state) async {
    await _prefs.setString(petStateKey, jsonEncode(state.toJson()));
  }

  UserSync? getProfile() {
    final raw = _prefs.getString(profileKey);
    if (raw == null) return null;
    try {
      return UserSync.fromJson(jsonDecode(raw) as Map<String, dynamic>);
    } catch (error) {
      return null;
    }
  }

  Future<void> setProfile(UserSync profile) async {
    await _prefs.setString(profileKey, jsonEncode(profile.toJson()));
  }

  List<PetAction> getPetActionList() {
    final actions = _prefs.getStringList(petActionListKey);
    if (actions == null) return [];
    return actions
        .map((a) => PetAction.fromJson(jsonDecode(a) as Map<String, dynamic>))
        .toList();
  }

  Future<void> setPetActionList(List<PetAction> actions) async {
    await _prefs.setStringList(
      petActionListKey,
      actions.map((a) => jsonEncode(a.toJson())).toList(),
    );
  }

  Future<void> clear() async {
    await _prefs.remove(petStateKey);
    await _prefs.remove(profileKey);
    await _prefs.remove(petActionListKey);
  }
}
