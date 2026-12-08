import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';

abstract final class KaucjuszSprites {
  static String path(Age age, Mood mood, Reaction? reaction) {
    if (reaction != null) {
      return _file(age, reaction.name);
    } else {
      return _file(age, mood.name);
    }
  }

  static List<String> allPaths(Age age) {
    List<String> paths = [];
    for (var mood in Mood.values) {
      paths.add(_file(age, mood.name));
    }
    for (var reaction in Reaction.values) {
      paths.add(_file(age, reaction.name));
    }

    return paths;
  }

  static String _file(Age age, String state) {
    return "assets/kaucjusz_${age.name}/kaucjusz_${age.name}_$state.png";
  }
}
