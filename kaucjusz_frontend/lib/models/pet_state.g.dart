// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'pet_state.dart';

// **************************************************************************
// JsonSerializableGenerator
// **************************************************************************

PetState _$PetStateFromJson(Map<String, dynamic> json) => PetState(
  level: (json['level'] as num).toInt(),
  experience: (json['experience'] as num).toInt(),
  xpToNextLevel: (json['xpToNextLevel'] as num).toInt(),
  baseHunger: (json['baseHunger'] as num).toInt(),
  baseMood: (json['baseMood'] as num).toInt(),
  lastInteractionAt: DateTime.parse(json['lastInteractionAt'] as String),
  currentHunger: (json['currentHunger'] as num).toInt(),
  currentMood: (json['currentMood'] as num).toInt(),
  moodState: $enumDecode(_$MoodEnumMap, json['moodState']),
  rngSeed: json['rngSeed'] as String,
  actionSeq: (json['actionSeq'] as num).toInt(),
  serverTime: DateTime.parse(json['serverTime'] as String),
  config: PetConfig.fromJson(json['config'] as Map<String, dynamic>),
  name: json['name'] as String,
);

Map<String, dynamic> _$PetStateToJson(PetState instance) => <String, dynamic>{
  'level': instance.level,
  'experience': instance.experience,
  'xpToNextLevel': instance.xpToNextLevel,
  'baseHunger': instance.baseHunger,
  'baseMood': instance.baseMood,
  'lastInteractionAt': instance.lastInteractionAt.toIso8601String(),
  'currentHunger': instance.currentHunger,
  'currentMood': instance.currentMood,
  'moodState': _$MoodEnumMap[instance.moodState]!,
  'rngSeed': instance.rngSeed,
  'actionSeq': instance.actionSeq,
  'serverTime': instance.serverTime.toIso8601String(),
  'config': instance.config.toJson(),
  'name': instance.name,
};

const _$MoodEnumMap = {
  Mood.happy: 'HAPPY',
  Mood.neutral: 'NEUTRAL',
  Mood.hungry: 'HUNGRY',
  Mood.sleeping: 'SLEEPING',
};

PetConfig _$PetConfigFromJson(Map<String, dynamic> json) => PetConfig(
  gracePeriodMinutes: (json['gracePeriodMinutes'] as num).toInt(),
  tickMinutes: (json['tickMinutes'] as num).toInt(),
  hungerDecayPerTick: (json['hungerDecayPerTick'] as num).toInt(),
  moodDecayEveryNTicks: (json['moodDecayEveryNTicks'] as num).toInt(),
  hungryMoodThreshold: (json['hungryMoodThreshold'] as num).toInt(),
  maxDecayTicks: (json['maxDecayTicks'] as num).toInt(),
  feedCostPoints: (json['feedCostPoints'] as num).toInt(),
  feedBaseHungerGain: (json['feedBaseHungerGain'] as num).toInt(),
  feedBaseXpGain: (json['feedBaseXpGain'] as num).toInt(),
  rngVariancePercent: (json['rngVariancePercent'] as num).toInt(),
  baseXpToLevelUp: (json['baseXpToLevelUp'] as num).toInt(),
  xpStepPerLevel: (json['xpStepPerLevel'] as num).toInt(),
  maxOfflineHours: (json['maxOfflineHours'] as num).toInt(),
  maxFutureDriftSeconds: (json['maxFutureDriftSeconds'] as num).toInt(),
  maxSyncBatchSize: (json['maxSyncBatchSize'] as num).toInt(),
  feedBaseMoodGain: (json['feedBaseMoodGain'] as num).toInt(),
  playHungerCost: (json['playHungerCost'] as num).toInt(),
  playMinHunger: (json['playMinHunger'] as num).toInt(),
  playBaseMoodGain: (json['playBaseMoodGain'] as num).toInt(),
  playBaseXpGain: (json['playBaseXpGain'] as num).toInt(),
  feedHappyMoodThreshold: (json['feedHappyMoodThreshold'] as num).toInt(),
  feedHappyBonusPercent: (json['feedHappyBonusPercent'] as num).toInt(),
);

Map<String, dynamic> _$PetConfigToJson(PetConfig instance) => <String, dynamic>{
  'gracePeriodMinutes': instance.gracePeriodMinutes,
  'tickMinutes': instance.tickMinutes,
  'hungerDecayPerTick': instance.hungerDecayPerTick,
  'moodDecayEveryNTicks': instance.moodDecayEveryNTicks,
  'hungryMoodThreshold': instance.hungryMoodThreshold,
  'maxDecayTicks': instance.maxDecayTicks,
  'feedCostPoints': instance.feedCostPoints,
  'feedBaseMoodGain': instance.feedBaseMoodGain,
  'feedBaseHungerGain': instance.feedBaseHungerGain,
  'feedBaseXpGain': instance.feedBaseXpGain,
  'rngVariancePercent': instance.rngVariancePercent,
  'baseXpToLevelUp': instance.baseXpToLevelUp,
  'xpStepPerLevel': instance.xpStepPerLevel,
  'maxOfflineHours': instance.maxOfflineHours,
  'maxFutureDriftSeconds': instance.maxFutureDriftSeconds,
  'maxSyncBatchSize': instance.maxSyncBatchSize,
  'playHungerCost': instance.playHungerCost,
  'playMinHunger': instance.playMinHunger,
  'playBaseMoodGain': instance.playBaseMoodGain,
  'playBaseXpGain': instance.playBaseXpGain,
  'feedHappyMoodThreshold': instance.feedHappyMoodThreshold,
  'feedHappyBonusPercent': instance.feedHappyBonusPercent,
};

PetSync _$PetSyncFromJson(Map<String, dynamic> json) => PetSync(
  actions: (json['actions'] as List<dynamic>)
      .map((e) => PetAction.fromJson(e as Map<String, dynamic>))
      .toList(),
);

Map<String, dynamic> _$PetSyncToJson(PetSync instance) => <String, dynamic>{
  'actions': instance.actions.map((e) => e.toJson()).toList(),
};

PetAction _$PetActionFromJson(Map<String, dynamic> json) => PetAction(
  operationId: json['operationId'] as String,
  actionType: $enumDecode(_$PetActionTypeEnumMap, json['actionType']),
  expectedSeq: (json['expectedSeq'] as num).toInt(),
  clientTimestamp: DateTime.parse(json['clientTimestamp'] as String),
);

Map<String, dynamic> _$PetActionToJson(PetAction instance) => <String, dynamic>{
  'operationId': instance.operationId,
  'actionType': _$PetActionTypeEnumMap[instance.actionType]!,
  'expectedSeq': instance.expectedSeq,
  'clientTimestamp': instance.clientTimestamp.toIso8601String(),
};

const _$PetActionTypeEnumMap = {
  PetActionType.feed: 'FEED',
  PetActionType.play: 'PLAY',
};

PetSyncResponse _$PetSyncResponseFromJson(Map<String, dynamic> json) =>
    PetSyncResponse(
      appliedOperationIds: (json['appliedOperationIds'] as List<dynamic>)
          .map((e) => e as String)
          .toList(),
      rejectedOperations: (json['rejectedOperations'] as List<dynamic>)
          .map((e) => PetRejectedOperation.fromJson(e as Map<String, dynamic>))
          .toList(),
      pet: PetState.fromJson(json['pet'] as Map<String, dynamic>),
      balance: PetBalance.fromJson(json['balance'] as Map<String, dynamic>),
    );

Map<String, dynamic> _$PetSyncResponseToJson(PetSyncResponse instance) =>
    <String, dynamic>{
      'appliedOperationIds': instance.appliedOperationIds,
      'rejectedOperations': instance.rejectedOperations
          .map((e) => e.toJson())
          .toList(),
      'pet': instance.pet.toJson(),
      'balance': instance.balance.toJson(),
    };

PetRejectedOperation _$PetRejectedOperationFromJson(
  Map<String, dynamic> json,
) => PetRejectedOperation(
  operationId: json['operationId'] as String,
  reason: $enumDecode(_$RejectedOperationReasonEnumMap, json['reason']),
);

Map<String, dynamic> _$PetRejectedOperationToJson(
  PetRejectedOperation instance,
) => <String, dynamic>{
  'operationId': instance.operationId,
  'reason': _$RejectedOperationReasonEnumMap[instance.reason]!,
};

const _$RejectedOperationReasonEnumMap = {
  RejectedOperationReason.sequenceMismatch: 'SEQUENCE_MISMATCH',
  RejectedOperationReason.invalidTimestamp: 'INVALID_TIMESTAMP',
  RejectedOperationReason.petAlreadyFull: 'PET_ALREADY_FULL',
  RejectedOperationReason.insufficientPoints: 'INSUFFICIENT_POINTS',
  RejectedOperationReason.petAlreadyHappy: 'PET_ALREADY_HAPPY',
  RejectedOperationReason.petTooHungry: 'PET_TOO_HUNGRY',
};

PetBalance _$PetBalanceFromJson(Map<String, dynamic> json) => PetBalance(
  currentPoints: (json['currentPoints'] as num).toInt(),
  lifetimePoints: (json['lifetimePoints'] as num).toInt(),
);

Map<String, dynamic> _$PetBalanceToJson(PetBalance instance) =>
    <String, dynamic>{
      'currentPoints': instance.currentPoints,
      'lifetimePoints': instance.lifetimePoints,
    };
