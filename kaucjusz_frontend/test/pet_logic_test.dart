import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/pet/logic/pet_decay_calculator.dart';
import 'package:kaucjusz_go/pet/logic/pet_deterministic_rng.dart';
import 'package:kaucjusz_go/pet/logic/pet_feed_simulator.dart';
import 'package:kaucjusz_go/pet/logic/pet_level_calculator.dart';

import 'support.dart';

// The same values are checked on the server, in PetLogicTest.java.
void main() {
  final start = DateTime.utc(2026, 12, 1, 12);

  group("decay", () {
    final decay = PetDecayCalculator(config: config);

    void expectDecay(int minutes, int hunger, int mood, Mood state) {
      final result = decay.calculate(
        80,
        90,
        start,
        start.add(Duration(minutes: minutes)),
      );
      expect(result, (hunger: hunger, mood: mood, moodState: state));
    }

    test("hunger and mood fall after the grace period", () {
      expectDecay(29, 80, 90, Mood.happy);
      expectDecay(30, 79, 90, Mood.happy);
      expectDecay(60, 77, 89, Mood.happy);
      expectDecay(24 * 60, 0, 20, Mood.hungry);
      expectDecay(7 * 24 * 60, 0, 0, Mood.sleeping);
    });

    test("a clock moved back does not change the pet", () {
      expectDecay(-60, 80, 90, Mood.happy);
    });
  });

  test("the app draws the same bonuses as the server", () {
    final rng = PetDeterministicRng(config: config);
    List<int> deltas(String stat) => [
      for (var seq = 0; seq < 6; seq++) rng.percentDelta("a3f9c0", seq, stat),
    ];

    expect(deltas("HUNGER"), [-4, 2, -7, 0, -7, -10]);
    expect(deltas("MOOD"), [4, -4, -9, -3, 0, 8]);
    expect(deltas("XP"), [2, -2, 7, -9, -4, 2]);
  });

  test("experience can raise more than one level", () {
    final levels = PetLevelCalculator(config: config);

    expect(levels.requiredXp(1), 100);
    expect(levels.requiredXp(2), 150);
    expect(levels.addExperience(1, 90, 170), (level: 3, experience: 10));
  });

  group("feeding", () {
    final simulator = PetFeedSimulator();

    test("costs points and raises hunger, mood and experience", () {
      final result = simulator.applyFeed(petState(), 100, start);

      expect(result.reason, isNull);
      expect(result.newBalance, 80);
      expect(result.newState.actionSeq, 1);
      expect(result.newState.baseHunger, greaterThan(50));
      expect(result.newState.baseMood, greaterThan(50));
      expect(result.newState.experience, greaterThan(0));
    });

    test("is refused when the pet is full", () {
      final result = simulator.applyFeed(petState(hunger: 100), 100, start);

      expect(result.reason, RejectedOperationReason.petAlreadyFull);
      expect(result.newBalance, 100);
    });

    test("is refused without enough points", () {
      final result = simulator.applyFeed(petState(), 19, start);

      expect(result.reason, RejectedOperationReason.insufficientPoints);
      expect(result.newBalance, 19);
    });

    test("is refused with a time before the last action", () {
      final result = simulator.applyFeed(
        petState(),
        100,
        start.subtract(const Duration(minutes: 1)),
      );

      expect(result.reason, RejectedOperationReason.invalidTimestamp);
    });
  });

  group("playing", () {
    final simulator = PetFeedSimulator();

    test("raises mood and costs 10 hunger", () {
      final result = simulator.applyPlay(petState(), start);

      expect(result.reason, isNull);
      expect(result.newState.baseHunger, 40);
      expect(result.newState.baseMood, greaterThan(50));
    });

    test("is refused when the pet is hungry or already happy", () {
      expect(
        simulator.applyPlay(petState(hunger: 14), start).reason,
        RejectedOperationReason.petTooHungry,
      );
      expect(
        simulator.applyPlay(petState(mood: 100), start).reason,
        RejectedOperationReason.petAlreadyHappy,
      );
    });
  });
}
