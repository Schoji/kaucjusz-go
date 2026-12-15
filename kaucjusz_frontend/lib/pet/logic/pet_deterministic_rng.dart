import 'dart:convert';
import 'dart:typed_data';

import 'package:crypto/crypto.dart';
import 'package:kaucjusz_go/models/pet_state.dart';

class PetDeterministicRng {
  final PetConfig config;

  PetDeterministicRng({required this.config});

  int percentDelta(String rngSeed, int actionSeq, String statName) {
    if (config.rngVariancePercent == 0) return 0;
    final List<int> hash = sha256
        .convert(utf8.encode("$rngSeed:$actionSeq:$statName"))
        .bytes;

    final unsigned = ByteData.sublistView(
      Uint8List.fromList(hash),
    ).getUint32(0, Endian.big);

    return unsigned % (2 * config.rngVariancePercent + 1) -
        config.rngVariancePercent;
  }

  int applyVariance(
    int baseGain,
    String rngSeed,
    int actionSeq,
    String statName, [
    int bonusPercent = 0,
  ]) {
    if (baseGain == 0) return 0;

    return (baseGain *
                (100 +
                    percentDelta(rngSeed, actionSeq, statName) +
                    bonusPercent) +
            50) ~/
        100;
  }
}
