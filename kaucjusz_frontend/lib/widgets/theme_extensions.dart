import 'package:flutter/material.dart';

extension EmphasizedText on TextTheme {
  TextStyle? get headlineLargeEmphasized =>
      headlineLarge?.copyWith(fontWeight: FontWeight.w500);

  TextStyle? get headlineMediumEmphasized =>
      headlineMedium?.copyWith(fontWeight: FontWeight.w500);

  TextStyle? get headlineSmallEmphasized =>
      headlineSmall?.copyWith(fontWeight: FontWeight.w500);

  TextStyle? get displayMediumEmphasized =>
      displayMedium?.copyWith(fontWeight: FontWeight.w500);

  TextStyle? get titleMediumEmphasized =>
      titleMedium?.copyWith(fontWeight: FontWeight.w500);

  TextStyle? get bodyMediumEmphasized =>
      bodyMedium?.copyWith(fontWeight: FontWeight.w500);

  TextStyle? get bodyLargeEmphasized =>
      bodyLarge?.copyWith(fontWeight: FontWeight.w500);
}

// na wypadek gdyby feliks zmienił zdanie z kolorami w ciemnym motywie
extension PodiumColors on ColorScheme {
  LinearGradient get podiumGoldGradient => brightness == .light
      ? _podiumGradient(Color(0xFFF7EAC5), Color(0xFFEED382), [0.0, 0.7])
      : _podiumGradient(Color(0xFFE0B01F), Color(0xFF876A12), [0.3, 1.0]);

  LinearGradient get podiumSilverGradient => brightness == .light
      ? _podiumGradient(Color(0xFFE4E8E3), Color(0xFFC8CFC6), [0.3, 1.0])
      : _podiumGradient(Color(0xFF999999), Color(0xFF666666), [0.0, 0.7]);

  LinearGradient get podiumBronzeGradient => brightness == .light
      ? _podiumGradient(Color(0xFFEBD6C7), Color(0xFFD8B194), [0.0, 0.7])
      : _podiumGradient(Color(0xFFBB7744), Color(0xFF704729), [0.3, 1.0]);

  Color get onPodiumGold => Color(0xFF423300);

  Color get onPodiumSilver =>
      brightness == .light ? Color(0xFF313830) : Color(0xFF262626);

  Color get onPodiumBronze => Color(0xFF472812);

  LinearGradient _podiumGradient(Color top, Color bottom, List<double> stops) =>
      LinearGradient(
        begin: Alignment.topCenter,
        end: Alignment.bottomCenter,
        colors: [top, bottom],
        stops: stops,
      );

  Color get podiumGoldRing =>
      brightness == .light ? Color(0xFFEED382) : Color(0xFFE0B01F);

  Color get podiumSilverRing =>
      brightness == .light ? Color(0xFFCDCDCD) : Color(0xFF989898);

  Color get podiumBronzeRing =>
      brightness == .light ? Color(0xFFD8B194) : Color(0xFFBA7744);
}
