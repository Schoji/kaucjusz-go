import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/pet_storage.dart';
import 'package:kaucjusz_go/service/user_service.dart';

import 'support.dart';

// The server sends times without fractions of a second.
DateTime lastInteraction() {
  final seconds = DateTime.now().millisecondsSinceEpoch ~/ 1000 - 60;
  return DateTime.fromMillisecondsSinceEpoch(seconds * 1000, isUtc: true);
}

void main() {
  setUp(setUpApp);
  tearDown(() => KaucjuszService().clear());

  test(
    "feeding without network is saved and sent once after reconnecting",
    () async {
      final now = lastInteraction();
      KaucjuszService().state = petState(lastInteractionAt: now);
      UserService().profile = profile(points: 100);

      await withServer((_) => offline(), () async {
        expect(await KaucjuszService().feed(), isNull);
      });

      expect(KaucjuszService().state!.actionSeq, 1);
      expect(UserService().profile!.currentPoints, 80);
      final queue = PetStorageService().getPetActionList();
      expect(queue, hasLength(1));

      final sent = <String>[];
      final serverPet = petState(
        hunger: 75,
        actionSeq: 1,
        lastInteractionAt: now,
      );
      http.Response server(http.Request request) {
        if (request.url.path.endsWith("/pet/sync")) {
          final actions = jsonDecode(request.body)["actions"] as List;
          sent.addAll(actions.map((a) => a["operationId"] as String));
          return json({
            "appliedOperationIds": sent,
            "rejectedOperations": [],
            "pet": serverPet.toJson(),
            "balance": {"currentPoints": 80, "lifetimePoints": 100},
          });
        }
        return json(serverPet.toJson());
      }

      await withServer(server, () async {
        await KaucjuszService().refresh();
        await KaucjuszService().refresh();
      });

      expect(sent, [queue.single.operationId]);
      expect(PetStorageService().getPetActionList(), isEmpty);
      expect(KaucjuszService().state!.baseHunger, 75);
      expect(UserService().profile!.currentPoints, 80);
    },
  );

  test(
    "the server state replaces the local one after a rejected action",
    () async {
      final now = lastInteraction();
      KaucjuszService().state = petState(lastInteractionAt: now);
      UserService().profile = profile(points: 100);

      await withServer(
        (request) => json({
          "appliedOperationIds": [],
          "rejectedOperations": [
            {
              "operationId": jsonDecode(
                request.body,
              )["actions"][0]["operationId"],
              "reason": "INSUFFICIENT_POINTS",
            },
          ],
          "pet": petState(lastInteractionAt: now).toJson(),
          "balance": {"currentPoints": 5, "lifetimePoints": 100},
        }),
        () async {
          final reason = await KaucjuszService().feed();
          expect(reason?.name, "insufficientPoints");
        },
      );

      expect(KaucjuszService().state!.actionSeq, 0);
      expect(UserService().profile!.currentPoints, 5);
    },
  );
}
