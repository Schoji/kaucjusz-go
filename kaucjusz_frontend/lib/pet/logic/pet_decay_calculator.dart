import 'package:kaucjusz_go/models/pet_state.dart';
import 'dart:math';

class PetDecayCalculator {
  final PetConfig config;

  PetDecayCalculator({required this.config});

  ({int hunger, int mood, Mood moodState}) calculate(
    int baseHunger,
    int baseMood,
    DateTime from,
    DateTime to,
  ) {
    from = from.toUtc();
    to = to.toUtc();

    final fromUtc = DateTime.utc(
      from.year,
      from.month,
      from.day,
      from.hour,
      from.minute,
      from.second,
    );
    final toUtc = DateTime.utc(
      to.year,
      to.month,
      to.day,
      to.hour,
      to.minute,
      to.second,
    );
    int elapsedMinutes = max(0, toUtc.difference(fromUtc).inMinutes);

    int ticks;
    if (elapsedMinutes < config.gracePeriodMinutes) {
      ticks = 0;
    } else {
      ticks =
          1 +
          (elapsedMinutes - config.gracePeriodMinutes) ~/ config.tickMinutes;
    }

    final int cappedTicks = min(ticks, config.maxDecayTicks);

    int hunger = baseHunger.clamp(0, 100);
    int mood = baseMood.clamp(0, 100);
    for (int t = 1; t <= cappedTicks; t++) {
      hunger = max(0, hunger - config.hungerDecayPerTick);
      if (hunger < config.hungryMoodThreshold ||
          t % config.moodDecayEveryNTicks == 0) {
        mood = max(0, mood - 1);
      }

      if (mood == 0 && hunger == 0) break;
    }

    return (hunger: hunger, mood: mood, moodState: moodStateFor(hunger, mood));
  }

  Mood moodStateFor(int hunger, int mood) {
    Mood finalMood;
    if (hunger == 0 && mood == 0) {
      finalMood = .sleeping;
    } else if (hunger < config.hungryMoodThreshold) {
      finalMood = .hungry;
    } else if (mood >= 70) {
      finalMood = .happy;
    } else {
      finalMood = .neutral;
    }

    return finalMood;
  }
}
