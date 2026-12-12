import 'package:kaucjusz_go/models/pet_state.dart';

class PetLevelCalculator {
  final PetConfig config;

  PetLevelCalculator({required this.config});

  int requiredXp(int level) {
    return config.baseXpToLevelUp + (level - 1) * config.xpStepPerLevel;
  }

  ({int level, int experience}) addExperience(
    int level,
    int currentExperience,
    int xpGain,
  ) {
    int xp = currentExperience + xpGain;
    int finalLevel = level;

    while (xp >= requiredXp(finalLevel)) {
      xp -= requiredXp(finalLevel);
      finalLevel += 1;
    }

    return (level: finalLevel, experience: xp);
  }
}
