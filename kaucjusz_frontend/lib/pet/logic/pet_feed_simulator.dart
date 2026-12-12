import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/pet/logic/pet_decay_calculator.dart';
import 'package:kaucjusz_go/pet/logic/pet_deterministic_rng.dart';
import 'package:kaucjusz_go/pet/logic/pet_level_calculator.dart';

class PetFeedSimulator {
  ({PetState newState, int newBalance, RejectedOperationReason? reason})
  applyFeed(PetState state, int balance, DateTime clientTimestamp) {
    final c = clientTimestamp.toUtc();
    final trimmedDateTime = DateTime.utc(
      c.year,
      c.month,
      c.day,
      c.hour,
      c.minute,
      c.second,
    );

    if (trimmedDateTime.isBefore(state.lastInteractionAt)) {
      return (newState: state, newBalance: balance, reason: .invalidTimestamp);
    }

    final petDecayCalc = PetDecayCalculator(config: state.config);

    final decayed = petDecayCalc.calculate(
      state.baseHunger,
      state.baseMood,
      state.lastInteractionAt,
      trimmedDateTime,
    );

    if (decayed.hunger >= 100) {
      return (newState: state, newBalance: balance, reason: .petAlreadyFull);
    }

    if (balance < state.config.feedCostPoints) {
      return (
        newState: state,
        newBalance: balance,
        reason: .insufficientPoints,
      );
    }

    final rng = PetDeterministicRng(config: state.config);
    final hungerGrowth = rng.applyVariance(
      state.config.feedBaseHungerGain,
      state.rngSeed,
      state.actionSeq,
      "HUNGER",
    );
    final int bonusXP = decayed.mood >= state.config.feedHappyMoodThreshold
        ? state.config.feedHappyBonusPercent
        : 0;
    final xpGrowth = rng.applyVariance(
      state.config.feedBaseXpGain,
      state.rngSeed,
      state.actionSeq,
      "XP",
      bonusXP,
    );
    final moodGrowth = rng.applyVariance(
      state.config.feedBaseMoodGain,
      state.rngSeed,
      state.actionSeq,
      "MOOD",
    );

    final petCalculator = PetLevelCalculator(config: state.config);

    final newLevel = petCalculator.addExperience(
      state.level,
      state.experience,
      xpGrowth,
    );

    final newHunger = (decayed.hunger + hungerGrowth).clamp(0, 100);
    final newMood = (decayed.mood + moodGrowth).clamp(0, 100);

    final PetState newState = state.copyWith(
      baseHunger: newHunger,
      baseMood: newMood,
      lastInteractionAt: trimmedDateTime,
      level: newLevel.level,
      experience: newLevel.experience,
      xpToNextLevel: petCalculator.requiredXp(newLevel.level),
      actionSeq: state.actionSeq + 1,
      currentHunger: newHunger,
      currentMood: newMood,
      moodState: petDecayCalc.moodStateFor(newHunger, newMood),
    );

    return (
      newState: newState,
      newBalance: balance - state.config.feedCostPoints,
      reason: null,
    );
  }

  ({PetState newState, RejectedOperationReason? reason}) applyPlay(
    PetState state,
    DateTime clientTimestamp,
  ) {
    final c = clientTimestamp.toUtc();
    final trimmedDateTime = DateTime.utc(
      c.year,
      c.month,
      c.day,
      c.hour,
      c.minute,
      c.second,
    );

    if (trimmedDateTime.isBefore(state.lastInteractionAt)) {
      return (newState: state, reason: .invalidTimestamp);
    }

    final petDecayCalc = PetDecayCalculator(config: state.config);

    final decayed = petDecayCalc.calculate(
      state.baseHunger,
      state.baseMood,
      state.lastInteractionAt,
      trimmedDateTime,
    );

    if (decayed.mood >= 100) {
      return (newState: state, reason: .petAlreadyHappy);
    }

    if (decayed.hunger < state.config.playMinHunger) {
      return (newState: state, reason: .petTooHungry);
    }

    final rng = PetDeterministicRng(config: state.config);

    final xpGrowth = rng.applyVariance(
      state.config.playBaseXpGain,
      state.rngSeed,
      state.actionSeq,
      "XP",
    );
    final moodGrowth = rng.applyVariance(
      state.config.playBaseMoodGain,
      state.rngSeed,
      state.actionSeq,
      "MOOD",
    );

    final petCalculator = PetLevelCalculator(config: state.config);

    final newLevel = petCalculator.addExperience(
      state.level,
      state.experience,
      xpGrowth,
    );

    final newHunger = (decayed.hunger - state.config.playHungerCost).clamp(
      0,
      100,
    );
    final newMood = (decayed.mood + moodGrowth).clamp(0, 100);

    final PetState newState = state.copyWith(
      baseHunger: newHunger,
      baseMood: newMood,
      lastInteractionAt: trimmedDateTime,
      level: newLevel.level,
      experience: newLevel.experience,
      xpToNextLevel: petCalculator.requiredXp(newLevel.level),
      actionSeq: state.actionSeq + 1,
      currentHunger: newHunger,
      currentMood: newMood,
      moodState: petDecayCalc.moodStateFor(newHunger, newMood),
    );

    return (newState: newState, reason: null);
  }
}
