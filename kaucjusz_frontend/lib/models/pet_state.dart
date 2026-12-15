import 'package:json_annotation/json_annotation.dart';
part 'pet_state.g.dart';

@JsonEnum(fieldRename: .screamingSnake)
enum PetActionType { feed, play }

@JsonEnum(fieldRename: .screamingSnake)
enum Mood { happy, neutral, hungry, sleeping }

@JsonEnum(fieldRename: .screamingSnake)
enum RejectedOperationReason {
  sequenceMismatch,
  invalidTimestamp,
  petAlreadyFull,
  insufficientPoints,
  petAlreadyHappy,
  petTooHungry;

  bool get isUserFacing => switch (this) {
    sequenceMismatch || invalidTimestamp => false,
    _ => true,
  };
}

@JsonSerializable(explicitToJson: true)
class PetState {
  factory PetState.fromJson(Map<String, dynamic> json) =>
      _$PetStateFromJson(json);

  Map<String, dynamic> toJson() => _$PetStateToJson(this);

  final int level;
  final int experience;
  final int xpToNextLevel;
  final int baseHunger;
  final int baseMood;
  final DateTime lastInteractionAt;
  final int currentHunger;
  final int currentMood;
  final Mood moodState;
  final String rngSeed;
  final int actionSeq;
  final DateTime serverTime;
  final PetConfig config;
  final String name;

  PetState({
    required this.level,
    required this.experience,
    required this.xpToNextLevel,
    required this.baseHunger,
    required this.baseMood,
    required this.lastInteractionAt,
    required this.currentHunger,
    required this.currentMood,
    required this.moodState,
    required this.rngSeed,
    required this.actionSeq,
    required this.serverTime,
    required this.config,
    required this.name,
  });

  PetState copyWith({
    int? level,
    int? experience,
    int? xpToNextLevel,
    int? baseHunger,
    int? baseMood,
    DateTime? lastInteractionAt,
    int? currentHunger,
    int? currentMood,
    Mood? moodState,
    String? rngSeed,
    int? actionSeq,
    DateTime? serverTime,
    PetConfig? config,
    String? name,
  }) {
    return PetState(
      level: level ?? this.level,
      experience: experience ?? this.experience,
      xpToNextLevel: xpToNextLevel ?? this.xpToNextLevel,
      baseHunger: baseHunger ?? this.baseHunger,
      baseMood: baseMood ?? this.baseMood,
      lastInteractionAt: lastInteractionAt ?? this.lastInteractionAt,
      currentHunger: currentHunger ?? this.currentHunger,
      currentMood: currentMood ?? this.currentMood,
      moodState: moodState ?? this.moodState,
      rngSeed: rngSeed ?? this.rngSeed,
      actionSeq: actionSeq ?? this.actionSeq,
      serverTime: serverTime ?? this.serverTime,
      config: config ?? this.config,
      name: name ?? this.name,
    );
  }
}

@JsonSerializable()
class PetConfig {
  factory PetConfig.fromJson(Map<String, dynamic> json) =>
      _$PetConfigFromJson(json);

  Map<String, dynamic> toJson() => _$PetConfigToJson(this);

  final int gracePeriodMinutes;
  final int tickMinutes;
  final int hungerDecayPerTick;
  final int moodDecayEveryNTicks;
  final int hungryMoodThreshold;
  final int maxDecayTicks;
  final int feedCostPoints;
  final int feedBaseMoodGain;
  final int feedBaseHungerGain;
  final int feedBaseXpGain;
  final int rngVariancePercent;
  final int baseXpToLevelUp;
  final int xpStepPerLevel;
  final int maxOfflineHours;
  final int maxFutureDriftSeconds;
  final int maxSyncBatchSize;
  final int playHungerCost;
  final int playMinHunger;
  final int playBaseMoodGain;
  final int playBaseXpGain;
  final int feedHappyMoodThreshold;
  final int feedHappyBonusPercent;

  PetConfig({
    required this.gracePeriodMinutes,
    required this.tickMinutes,
    required this.hungerDecayPerTick,
    required this.moodDecayEveryNTicks,
    required this.hungryMoodThreshold,
    required this.maxDecayTicks,
    required this.feedCostPoints,
    required this.feedBaseHungerGain,
    required this.feedBaseXpGain,
    required this.rngVariancePercent,
    required this.baseXpToLevelUp,
    required this.xpStepPerLevel,
    required this.maxOfflineHours,
    required this.maxFutureDriftSeconds,
    required this.maxSyncBatchSize,
    required this.feedBaseMoodGain,
    required this.playHungerCost,
    required this.playMinHunger,
    required this.playBaseMoodGain,
    required this.playBaseXpGain,
    required this.feedHappyMoodThreshold,
    required this.feedHappyBonusPercent,
  });
}

@JsonSerializable(explicitToJson: true)
class PetSync {
  factory PetSync.fromJson(Map<String, dynamic> json) =>
      _$PetSyncFromJson(json);

  Map<String, dynamic> toJson() => _$PetSyncToJson(this);

  final List<PetAction> actions;

  PetSync({required this.actions});
}

@JsonSerializable()
class PetAction {
  factory PetAction.fromJson(Map<String, dynamic> json) =>
      _$PetActionFromJson(json);

  Map<String, dynamic> toJson() => _$PetActionToJson(this);

  final String operationId;
  final PetActionType actionType;
  final int expectedSeq;
  final DateTime clientTimestamp;

  PetAction({
    required this.operationId,
    required this.actionType,
    required this.expectedSeq,
    required this.clientTimestamp,
  });
}

@JsonSerializable(explicitToJson: true)
class PetSyncResponse {
  factory PetSyncResponse.fromJson(Map<String, dynamic> json) =>
      _$PetSyncResponseFromJson(json);

  Map<String, dynamic> toJson() => _$PetSyncResponseToJson(this);

  final List<String> appliedOperationIds;
  final List<PetRejectedOperation> rejectedOperations;
  final PetState pet;
  final PetBalance balance;

  PetSyncResponse({
    required this.appliedOperationIds,
    required this.rejectedOperations,
    required this.pet,
    required this.balance,
  });
}

@JsonSerializable()
class PetRejectedOperation {
  factory PetRejectedOperation.fromJson(Map<String, dynamic> json) =>
      _$PetRejectedOperationFromJson(json);

  Map<String, dynamic> toJson() => _$PetRejectedOperationToJson(this);

  final String operationId;
  final RejectedOperationReason reason;

  PetRejectedOperation({required this.operationId, required this.reason});
}

@JsonSerializable()
class PetBalance {
  factory PetBalance.fromJson(Map<String, dynamic> json) =>
      _$PetBalanceFromJson(json);

  Map<String, dynamic> toJson() => _$PetBalanceToJson(this);

  final int currentPoints;
  final int lifetimePoints;

  PetBalance({required this.currentPoints, required this.lifetimePoints});
}
