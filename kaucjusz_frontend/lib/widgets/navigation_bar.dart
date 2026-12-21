import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';

class NavBar extends StatelessWidget {
  const NavBar({super.key, required this.selectedIndex, this.onTap});

  final int selectedIndex;
  final ValueChanged<int>? onTap;

  @override
  Widget build(BuildContext context) {
    return NavigationBar(
      selectedIndex: selectedIndex, // Highlight the selected tab
      onDestinationSelected: onTap,
      destinations: const [
        NavigationDestination(
          icon: Icon(Icons.location_on_outlined),
          selectedIcon: Icon(Icons.location_on),
          label: 'Mapa',
        ),
        NavigationDestination(
          icon: _KaucjuszIcon(filled: false),
          selectedIcon: _KaucjuszIcon(filled: true),
          label: 'Kaucjusz',
        ),
        NavigationDestination(
          icon: Icon(Icons.bar_chart_outlined),
          selectedIcon: Icon(Icons.bar_chart),
          label: 'Ranking',
        ),
        NavigationDestination(
          icon: Icon(Icons.document_scanner_outlined),
          selectedIcon: Icon(Icons.document_scanner),
          label: 'Skanuj',
        ),
      ],
    );
  }
}

class _KaucjuszIcon extends StatelessWidget {
  const _KaucjuszIcon({required this.filled});

  final bool filled;

  @override
  Widget build(BuildContext context) {
    final iconTheme = IconTheme.of(context);
    final size = iconTheme.size ?? 24;
    final color =
        iconTheme.color ?? Theme.of(context).colorScheme.onSurfaceVariant;

    return SvgPicture.asset(
      filled ? 'assets/kaucjusz_nav_filled.svg' : 'assets/kaucjusz_nav.svg',
      width: size,
      height: size,
      colorFilter: ColorFilter.mode(color, BlendMode.srcIn),
    );
  }
}
