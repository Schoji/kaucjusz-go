import 'dart:async';

import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/pet/logic/pet_decay_calculator.dart';
import 'package:kaucjusz_go/pet/logic/pet_feed_simulator.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/pet_storage.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:uuid/uuid.dart';

const Duration reactionDelay = Duration(seconds: 3);

enum Reaction { happy }

enum Age { baby, junior, adult }

class KaucjuszService extends ChangeNotifier {
  static final _kaucjuszService = KaucjuszService._internal();

  factory KaucjuszService() {
    return _kaucjuszService;
  }

  PetState? state;

  KaucjuszService._internal();

  int get level => state?.level ?? 1;
  int get xp => state?.experience ?? 0;
  int get xpForNextLevel => state?.xpToNextLevel ?? 1;
  int get fullness => _decayed?.hunger ?? 0;
  int get happiness => _decayed?.mood ?? 0;

  ({int hunger, int mood, Mood moodState})? get _decayed {
    final s = state;
    if (s == null) return null;

    return PetDecayCalculator(
      config: s.config,
    ).calculate(s.baseHunger, s.baseMood, s.lastInteractionAt, DateTime.now());
  }

  String get name => state?.name ?? "Kaucjusz";

  // bool _busy =
  //     false; // określa czy mozna wykonac jakąś animacje czy jest coś co ją blokuje

  Age get age => switch (level) {
    < 5 => .baby,
    < 10 => .junior,
    _ => .adult,
  };
  Reaction? reaction;
  Mood get mood => _decayed?.moodState ?? .neutral;

  Timer? _reactionTimer;

  bool _busy = false;
  bool _syncing = false;

  Future<RejectedOperationReason?> feed() async {
    final s = state;
    if (s == null || _busy) return null;
    final points = UserService().profile?.currentPoints ?? 0;
    final lifetimePoints = UserService().profile?.lifetimePoints ?? 0;
    try {
      final now = DateTime.now().toUtc();

      final result = PetFeedSimulator().applyFeed(s, points, now);

      final reason = result.reason;
      if (reason != null) {
        if (reason.isUserFacing) return reason;
        debugPrint(reason.toString());
        return null;
      } else {
        state = result.newState;
        PetStorageService().setPetState(result.newState);
        UserService().updateBalance(
          PetBalance(
            currentPoints: result.newBalance,
            lifetimePoints: lifetimePoints,
          ),
        );
        notifyListeners();
      }

      _busy = true;

      return await _enqueueAndSync(.feed, s.actionSeq, now);
    } catch (error) {
      return null;
    } finally {
      _busy = false;
    }
  }

  Future<RejectedOperationReason?> play() async {
    final s = state;
    if (s == null || _busy) return null;
    try {
      final now = DateTime.now().toUtc();

      final result = PetFeedSimulator().applyPlay(s, now);

      final reason = result.reason;
      if (reason != null) {
        if (reason.isUserFacing) return reason;
        debugPrint(reason.toString());
        return null;
      } else {
        state = result.newState;
        PetStorageService().setPetState(result.newState);
        _changeReaction(.happy);

        notifyListeners();
      }

      _busy = true;

      return await _enqueueAndSync(.play, s.actionSeq, now);
    } catch (error) {
      return null;
    } finally {
      _busy = false;
    }
  }

  Future<bool> rename(String newName) async {
    try {
      final pet = await DatabaseService().patchPetName(newName);
      final newState = state?.copyWith(name: pet.name);
      state = newState;
      if (newState != null) {
        PetStorageService().setPetState(newState);
      }
      notifyListeners();
      return true;
    } catch (error) {
      return false;
    }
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

  void clear() {
    state = null;
    _decayTimer?.cancel();
    _decayTimer = null;
    _reactionTimer?.cancel();
    _reactionTimer = null;
    reaction = null;
    notifyListeners();
  }

  Timer? _decayTimer;

  Future<void> refresh() async {
    final localState = PetStorageService().getPetState();

    if (localState != null) {
      state = localState;
      notifyListeners();
    }
    try {
      await _sync();
      await _fetchPet();
    } catch (error) {
      // brak sieci
    }
    _decayTimer ??= Timer.periodic(
      Duration(minutes: 1),
      (_) => notifyListeners(),
    );
  }

  Future<PetSyncResponse?> _sync() async {
    if (_syncing) {
      return null;
    }
    _syncing = true;

    try {
      PetSyncResponse? last;
      while (true) {
        final queue = PetStorageService().getPetActionList();
        if (queue.isEmpty) {
          break;
        }

        final PetSyncResponse response;

        try {
          response = await DatabaseService().postPetSync(
            PetSync(actions: queue),
          );
        } on ServerErrorException {
          await PetStorageService().setPetActionList([]);
          await _fetchPet();
          UserService().load();
          return null;
        }

        final appliedOps = response.appliedOperationIds.toSet();
        appliedOps.addAll(
          response.rejectedOperations.map((r) => r.operationId),
        );
        List<PetAction> rest = PetStorageService()
            .getPetActionList()
            .where((a) => !appliedOps.contains(a.operationId))
            .toList();

        if (response.rejectedOperations.isNotEmpty) {
          rest = [];
        }
        await PetStorageService().setPetActionList(rest);
        if (rest.isEmpty) {
          state = response.pet;
          PetStorageService().setPetState(response.pet);
          notifyListeners();
          UserService().updateBalance(response.balance);
        }
        last = response;
      }
      return last;
    } finally {
      _syncing = false;
    }
  }

  Future<RejectedOperationReason?> _enqueueAndSync(
    PetActionType type,
    int expectedSeq,
    DateTime now,
  ) async {
    final action = PetAction(
      operationId: Uuid().v4(),
      actionType: type,
      expectedSeq: expectedSeq,
      clientTimestamp: now,
    );

    final queue = PetStorageService().getPetActionList();
    queue.add(action);
    await PetStorageService().setPetActionList(queue);

    final response = await _sync();

    if (response != null && response.rejectedOperations.isNotEmpty) {
      final reason = response.rejectedOperations.first.reason;
      if (reason.isUserFacing) return reason;
      debugPrint("Sync rejected: ${reason.name}");
    }

    return null;
  }

  Future<void> _fetchPet() async {
    final pet = await DatabaseService().getPet();
    if (PetStorageService().getPetActionList().isNotEmpty) return;
    state = pet;
    await PetStorageService().setPetState(pet);
    notifyListeners();
  }
}
