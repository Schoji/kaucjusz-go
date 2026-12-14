import 'package:flutter/material.dart';
import 'package:kaucjusz_go/home_shell.dart';
import 'package:kaucjusz_go/register/register_page.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';

enum _GateStatus { loading, needsRegistration, ready, error }

class ProfileGate extends StatefulWidget {
  const ProfileGate({super.key});

  @override
  State<ProfileGate> createState() => _ProfileGateState();
}

class _ProfileGateState extends State<ProfileGate> {
  _GateStatus state = .loading;

  Future<void> _load() async {
    try {
      if (state != .loading) {
        setState(() => state = .loading);
      }
      final future = UserService().load();
      if (UserService().profile != null) {
        if (!mounted) return;
        setState(() => state = .ready);
      }

      await future;
      if (!mounted) return;
      setState(() => state = .ready);
    } on UserNotRegisteredException {
      if (!mounted) return;
      setState(() => state = .needsRegistration);
    } catch (error) {
      debugPrint(error.toString());
      if (UserService().profile != null) {
        if (!mounted) return;
        setState(() => state = .ready);
        return;
      }
      if (!mounted) return;
      setState(() => state = .error);
    }
  }

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  Widget build(BuildContext context) {
    switch (state) {
      case _GateStatus.loading:
        return Scaffold(body: Center(child: CircularProgressIndicator()));
      case _GateStatus.needsRegistration:
        return RegisterPage(onRegistered: () => setState(() => state = .ready));
      case _GateStatus.ready:
        return HomeShell();
      case _GateStatus.error:
        return Scaffold(
          body: Center(
            child: Column(
              mainAxisAlignment: .center,
              children: [
                Text("Wystąpił błąd"),
                FilledButton(onPressed: _load, child: Text("Spróbuj ponownie")),
              ],
            ),
          ),
        );
    }
  }
}
