import 'dart:async';
import 'dart:math';

import 'package:flutter/material.dart';

const Duration reactionDelay = Duration(seconds: 3);

enum Mood {
  happy,
  neutral,
  hungry,
  sleeping;

  static Mood random() => values[Random().nextInt(values.length)];
}

enum Reaction { happy }

enum Age { baby, junior, adult }

class KaucjuszService extends ChangeNotifier {
  static final _kaucjuszService = KaucjuszService._internal();

  factory KaucjuszService() {
    return _kaucjuszService;
  }

  KaucjuszService._internal();

  int level = 10;
  int xp = 200;
  int xpForNextLevel = 500;

  double _fullness = 0.2;
  double get fullness => _fullness;
  set fullness(double value) => _fullness = value.clamp(0, 1);

  double _happiness = 0.4;
  double get happiness => _happiness;
  set happiness(double value) => _happiness = value.clamp(0, 1);

  String name = "Kaucjusz";

  // bool _busy =
  //     false; // określa czy mozna wykonac jakąś animacje czy jest coś co ją blokuje

  Age age = .adult;
  Reaction? reaction;
  Mood mood = .neutral;

  Timer? _reactionTimer;

  void play() {
    happiness += 0.3;
    _changeReaction(.happy);
  }

  void loop() {
    final delay = Duration(seconds: 1);

    Timer(delay, () {
      fullness -= 0.005;
      happiness -= 0.005;
      notifyListeners();
      loop();
    });
  }

  void _changeReaction(Reaction newReaction) {
    _reactionTimer?.cancel();

    reaction = newReaction;
    notifyListeners();
    _reactionTimer = Timer(reactionDelay, () {
      reaction = null;
      notifyListeners();
    });
  }
}
