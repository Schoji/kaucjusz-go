import 'package:flutter/material.dart';
import 'package:kaucjusz_go/map/map_page.dart';
import 'package:kaucjusz_go/pet/pet_page.dart';
import 'package:kaucjusz_go/rank/rank_page.dart';
import 'package:kaucjusz_go/receipt/receipt_page.dart';

import 'package:kaucjusz_go/service/kaucjusz_service.dart';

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

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;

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
    return PopScope(
      canPop: _selectedIndex == 0,
      onPopInvokedWithResult: (didPop, result) {
        if (didPop) return;
        setState(() => _selectedIndex = 0);
      },
      child: Scaffold(
        appBar:
            _selectedIndex != 3 && _selectedIndex != 1 && _selectedIndex != 0
            ? AppBar(
                centerTitle: false,
                title: switch (_selectedIndex) {
                  2 => Text("Najwięksi kaucjusze"),
                  _ => null,
                },
              )
            : null,
        extendBodyBehindAppBar: _selectedIndex == 3 ? true : false,
        resizeToAvoidBottomInset: _selectedIndex == 1 ? false : true,
        body: IndexedStack(
          index: _selectedIndex,
          children: [
            MapPage(
              onSheetVisibilityChanged: (value) => {
                setState(() {
                  navbarVisible = !value;
                }),
              },
            ),
            _selectedIndex == 1 ? PetPage() : const SizedBox.shrink(),
            RankPage(isActive: _selectedIndex == 2),
            _selectedIndex == 3 ? ReceiptPage() : const SizedBox.shrink(),
          ],
        ),
        extendBody: _selectedIndex == 0,
        bottomNavigationBar: AnimatedSlide(
          offset: navbarVisible || _selectedIndex != 0
              ? Offset.zero
              : const Offset(0, 1),
          duration: Duration(milliseconds: 100),
          child: NavBar(
            selectedIndex: _selectedIndex,
            onTap: (value) => setState(() {
              _selectedIndex = value;
            }),
          ),
        ),
      ),
    );
  }
}
