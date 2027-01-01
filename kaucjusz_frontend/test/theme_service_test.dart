import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/service/theme_service.dart';

import 'support.dart';

void main() {
  setUp(setUpApp);

  test("the chosen theme is still set after restarting the app", () async {
    await ThemeService().setMode(ThemeMode.dark);

    ThemeService().mode = ThemeMode.system;
    await ThemeService.init();

    expect(ThemeService().mode, ThemeMode.dark);
  });
}
