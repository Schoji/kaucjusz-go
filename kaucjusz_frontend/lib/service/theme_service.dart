import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

const String themeModeKey = "theme_mode";

class ThemeService extends ChangeNotifier {
  static late SharedPreferences _prefs;

  static final _themeService = ThemeService._internal();

  factory ThemeService() {
    return _themeService;
  }

  ThemeService._internal();

  ThemeMode mode = ThemeMode.system;

  static Future<void> init() async {
    _prefs = await SharedPreferences.getInstance();
    final mode = _prefs.getString(themeModeKey);
    if (mode == null) return;
    _themeService.mode = ThemeMode.values.byName(mode);
  }

  Future<void> setMode(ThemeMode newMode) async {
    await _prefs.setString(themeModeKey, newMode.name);
    mode = newMode;
    notifyListeners();
  }
}
