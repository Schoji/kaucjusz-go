import 'package:flutter/material.dart';
import 'package:kaucjusz_go/map/map_page.dart';
import 'package:kaucjusz_go/pet/pet_page.dart';
import 'package:kaucjusz_go/rank/rank_page.dart';
import 'package:kaucjusz_go/receipt/receipt_page.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/widgets/navigation_bar.dart';

class HomeShell extends StatefulWidget {
  const HomeShell({super.key});

  @override
  State<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends State<HomeShell> {
  int _selectedIndex = 0;
  bool navbarVisible = true;

  late AppLifecycleListener _lifecycleListener;

  // tabiki uwu
  late final List<Widget> _screens = [
    MapPage(
      onSheetVisibilityChanged: (value) => {
        setState(() {
          navbarVisible = !value;
        }),
      },
    ),
    PetPage(),
    RankPage(),
    ReceiptPage(),
  ];

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      UserService().load().onError<UserNotRegisteredException>((
        error,
        stackTrace,
      ) async {
        await AuthService().signOut();
      });
      KaucjuszService().refresh();
    });
    _lifecycleListener = AppLifecycleListener(
      onResume: () => KaucjuszService().refresh(),
    );
  }

  @override
  void dispose() {
    _lifecycleListener.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: _selectedIndex != 3 && _selectedIndex != 1 && _selectedIndex != 0
          ? AppBar(
              centerTitle: false,
              title: switch (_selectedIndex) {
                2 => Text("Najwięksi kaucjusze"),
                _ => null,
              },
            )
          : null,
      extendBodyBehindAppBar: _selectedIndex == 3 ? true : false,
      body: _screens[_selectedIndex],
      extendBody: _selectedIndex == 0,
      bottomNavigationBar: AnimatedSlide(
        offset: navbarVisible ? Offset.zero : const Offset(0, 1),
        duration: Duration(milliseconds: 100),
        child: NavBar(
          selectedIndex: _selectedIndex,
          onTap: (value) => setState(() {
            _selectedIndex = value;
          }),
        ),
      ),
    );
  }
}
