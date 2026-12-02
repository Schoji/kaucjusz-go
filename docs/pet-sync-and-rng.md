# System Peta i Synchronizacji Offline — Dokumentacja Techniczna

## 1. Założenia architektoniczne

System obsługi peta w Kaucjusz Go został zaprojektowany tak, aby **tryb online i tryb offline korzystały dokładnie z tego samego mechanizmu** (`POST /api/pet/sync`):

- **Online:** aplikacja wysyła kolejkę zawierającą 1 akcję.
- **Offline:** aplikacja przelicza stan peta lokalnie (używając identycznego, deterministycznego silnika matematycznego i `rngSeed` otrzymanego od serwera), dopisuje akcje do kolejki FIFO, a po odzyskaniu sieci wysyła całą paczkę (do 50 akcji) w jednym żądaniu.
- **Źródło prawdy (Source of Truth):** backend zawsze odtwarza akcje na podstawie danych z bazy i zwraca autorytatywny stan peta (`pet`) oraz saldo punktów (`balance`). Frontend po każdym syncu **nadpisuje lokalny stan odpowiedzią serwera**.
- **Zakres offline:** tryb offline obejmuje wyłącznie akcje wydające już posiadane punkty (aktualnie `FEED`). Skanowanie paragonów zawsze wymaga weryfikacji po stronie serwera.

---

## 2. Kontrakt API

Wszystkie endpointy wymagają uwierzytelnienia (Firebase Bearer token) i operują na UTC z precyzją przycinaną do pełnych sekund (`truncatedTo(ChronoUnit.SECONDS)`).

### 2.1. Odczyt aktualnego stanu — `GET /api/pet`

Zwraca bazowy stan peta z bazy, bieżący stan przeliczony na czas serwera (`serverTime`), `rngSeed`, licznik `actionSeq` oraz aktywną konfigurację `config`.

```json
{
  "level": 1,
  "experience": 40,
  "xpToNextLevel": 100,
  "baseHunger": 80,
  "baseMood": 90,
  "lastInteractionAt": "2026-12-01T21:00:00Z",
  "currentHunger": 77,
  "currentMood": 89,
  "moodState": "HAPPY",
  "rngSeed": "a3f9c0...64_znaki_hex...",
  "actionSeq": 3,
  "serverTime": "2026-12-01T22:00:00Z",
  "config": {
    "gracePeriodMinutes": 30,
    "tickMinutes": 15,
    "hungerDecayPerTick": 1,
    "moodDecayEveryNTicks": 2,
    "hungryMoodThreshold": 30,
    "maxDecayTicks": 500,
    "feedCostPoints": 20,
    "feedBaseHungerGain": 25,
    "feedBaseMoodGain": 10,
    "feedBaseXpGain": 20,
    "rngVariancePercent": 10,
    "baseXpToLevelUp": 100,
    "xpStepPerLevel": 50,
    "maxOfflineHours": 48,
    "maxFutureDriftSeconds": 120,
    "maxSyncBatchSize": 50
  }
}
```

### 2.2. Synchronizacja akcji — `POST /api/pet/sync`

**Request (`PetSyncRequestDto`):**
Lista `actions` (min. 1, maks. 50 elementów), w kolejności chronologicznej (FIFO):

```json
{
  "actions": [
    {
      "operationId": "550e8400-e29b-41d4-a716-446655440000",
      "actionType": "FEED",
      "expectedSeq": 3,
      "clientTimestamp": "2026-12-01T21:45:00Z"
    }
  ]
}
```

- `operationId` — UUID v4 wygenerowany przez klienta (gwarancja idempotencji przy ponowieniu żądania).
- `actionType` — typ akcji (obecnie `FEED`).
- `expectedSeq` — wartość `actionSeq`, jaką klient widział przed wykonaniem tej akcji.
- `clientTimestamp` — czas UTC wykonania akcji na urządzeniu użytkownika.

**Response (`200 OK`, `PetSyncResponseDto`):**

```json
{
  "appliedOperationIds": [
    "550e8400-e29b-41d4-a716-446655440000"
  ],
  "rejectedOperations": [
    {
      "operationId": "660e8400-e29b-41d4-a716-446655440001",
      "reason": "INSUFFICIENT_POINTS"
    }
  ],
  "pet": { "...PetStateResponseDto..." },
  "balance": {
    "currentPoints": 10,
    "lifetimePoints": 150
  }
}
```

**Powody odrzucenia (`PetSyncRejectionReason`):**

| Kod                   | Kiedy występuje                                                                                                                                                                        |
| :-------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `SEQUENCE_MISMATCH`   | `expectedSeq != pet.actionSeq` lub wcześniejsza akcja w tej samej paczce została odrzucona.                                                                                            |
| `INVALID_TIMESTAMP`   | `clientTimestamp` jest starszy niż `pet.lastInteractionAt`, starszy niż `serverNow - maxOfflineHours` (48h) lub wybiegający w przyszłość o więcej niż `maxFutureDriftSeconds` (+120s). |
| `PET_ALREADY_FULL`    | W chwili `clientTimestamp` (po naliczeniu decayu) `currentHunger >= 100`.                                                                                                              |
| `INSUFFICIENT_POINTS` | Saldo `user.currentPoints` jest mniejsze niż `feedCostPoints`.                                                                                                                         |

---

## 3. Przebieg synchronizacji po stronie backendu

Cała paczka jest przetwarzana w **jednej transakcji bazodanowej (`@Transactional`)** z zastosowaniem strategii **partial apply** (do pierwszego błędu):

1. **Stała kolejność blokad (ochrona przed deadlockami i double-spendem):**
   - Najpierw pesymistyczny lock (`PESSIMISTIC_WRITE`) na `UserEntity` (`userService.getActiveUserForUpdate`).
   - Następnie pesymistyczny lock na `PetEntity` (`petRepository.findByUserIdForUpdate`).
   - Taka sama kolejność obowiązuje w `PointService`, więc równoległe żądania tego samego użytkownika kolejkują się bezpiecznie bez zakleszczeń.
2. **Przetwarzanie każdej akcji po kolei (`i = 0 .. N-1`):**
   - **Idempotencja:** jeśli `operationId` istnieje już w tabeli `processed_pet_operations` (lub pojawiło się wcześniej w tej samej paczce), akcja nie jest wykonywana ponownie — jej `operationId` trafia do `appliedOperationIds`, aby klient mógł ją bezpiecznie usunąć z lokalnej kolejki, i pętla przechodzi dalej (`continue`).
   - **Walidacje biznesowe:** kolejno sprawdzane są: `expectedSeq`, okno czasowe `clientTimestamp`, decay do `clientTimestamp` + `currentHunger < 100` oraz saldo `user.currentPoints >= feedCostPoints`.
   - **Partial apply przy błędzie:** jeśli którykolwiek warunek zawiedzie, backend **nie rzuca wyjątku i nie cofa transakcji** — zapisuje bieżącą akcję z konkretnym powodem, a wszystkie kolejne w paczce z powodem `SEQUENCE_MISMATCH`, po czym przerywa pętlę (`break`). Wcześniejsze poprawne akcje z tej paczki pozostają zatwierdzone.
   - **Aplikacja poprawnej akcji:**
     1. Pobranie punktów przez `pointService.spendPoints(..., TransactionType.FEED_PET)`.
     2. Wyliczenie zysków głodu, humoru i XP przez deterministyczne RNG dla pary `(pet.rngSeed, pet.actionSeq)`.
     3. Przeliczenie awansu poziomów (`PetLevelCalculator`).
     4. Aktualizacja encji `PetEntity`: `baseHunger` i `baseMood` ograniczone do `100`, `lastInteractionAt = clientTs`, nowe `level` i `experience`, inkrementacja `actionSeq = actionSeq + 1`.
     5. Zapis wpisu w `processed_pet_operations` (`saveAndFlush`).
3. **Finalizacja:** przeliczenie końcowego stanu peta na `serverNow` i zwrot `200 OK` z raportem `appliedOperationIds`, `rejectedOperations`, `pet` i `balance`.

---

## 4. Kontrakt matematyczny (identyczny w Javie i Darcie)

Aby stan wyświetlany w aplikacji offline był identyczny co do punktu z tym, co wyliczy serwer przy synchronizacji, oba środowiska muszą stosować dokładnie te same algorytmy (bez typów zmiennoprzecinkowych i bez natywnego `Random`).

### 4.1. Precyzja czasu

Wszystkie znaczniki czasu (`lastInteractionAt`, `clientTimestamp`, `serverTime`) są w **UTC** i przed porównaniami oraz obliczeniami są przycinane do pełnych sekund (`truncatedTo(ChronoUnit.SECONDS)`), co eliminuje różnice mikrosekundowe między JSON-em, Dartem i PostgreSQL.

### 4.2. Algorytm spadku statystyk — Decay (`PetDecayCalculator`)

Decay jest w 100% deterministyczny (bez losowości). Dla przedziału od `from` (`lastInteractionAt`) do `to` (`targetTime`):

1. Liczba pełnych minut, które upłynęły:
   ```text
   elapsedMinutes = max(0, minutesBetween(from, to))
   ```
2. Liczba ticków (z okresem karencji `gracePeriodMinutes` i krokiem `tickMinutes`, dzielenie całkowite):
   ```text
   if elapsedMinutes < gracePeriodMinutes:
       ticks = 0
   else:
       ticks = 1 + (elapsedMinutes - gracePeriodMinutes) / tickMinutes
   ```
3. Ograniczenie pętli: `cappedTicks = min(ticks, maxDecayTicks)` (domyślnie `500`).
4. Symulacja tick-po-ticku dla `t = 1 .. cappedTicks` (startując z `hunger = clamp(baseHunger, 0, 100)`, `mood = clamp(baseMood, 0, 100)`):
   - Najpierw zmniejsz głód: `hunger = max(0, hunger - hungerDecayPerTick)`.
   - Następnie, jeśli `hunger < hungryMoodThreshold` **lub** `t % moodDecayEveryNTicks == 0`, zmniejsz humor: `mood = max(0, mood - 1)`.
   - Jeśli `hunger == 0` oraz `mood == 0`, przerwij pętlę (`break`).
5. **Mapowanie na stan nastroju (`PetMoodState`)** — sprawdzane w dokładnie tej kolejności:
   1. `hunger == 0 && mood == 0` → `SLEEPING`
   2. `hunger < hungryMoodThreshold` (domyślnie `< 30`) → `HUNGRY`
   3. `mood >= 70` → `HAPPY`
   4. pozostałe przypadki → `NEUTRAL`

### 4.3. Algorytm deterministycznego RNG (`PetDeterministicRng`)

Każdy pet przy utworzeniu otrzymuje niezmienny, losowy `rngSeed` (32 losowe bajty z `SecureRandom` zapisane jako 64 znaki hex). Zamiast generatora PRNG zależnego od języka, wariancja `±rngVariancePercent` (domyślnie `±10%`) jest liczona z kryptograficznego skrótu **SHA-256**:

1. Zbuduj napis wejściowy w UTF-8:
   ```text
   <rngSeed>:<actionSeq>:<statName>
   ```
   gdzie `statName` przyjmuje jedną ze stałych wartości: `"HUNGER"`, `"MOOD"`, `"XP"`.
2. Oblicz 32-bajtowy hash `SHA-256` z tego napisu.
3. Odczytaj pierwsze 4 bajty jako **unsigned 32-bit integer w kolejności big-endian**:
   - Java: `ByteBuffer.wrap(hash).getInt() & 0xFFFFFFFFL`
   - Dart: `ByteData.sublistView(Uint8List.fromList(hash)).getUint32(0, Endian.big)`
4. Wyznacz przesunięcie procentowe `percentDelta` z przedziału `[-variance, +variance]`:
   ```text
   percentDelta = (unsigned % (2 * variance + 1)) - variance
   ```
   _(dla `variance = 10` daje wartości całkowite od `-10` do `+10`; dla `variance = 0` zwraca `0`)._
5. Oblicz końcowy zysk w **czystej arytmetyce całkowitoliczbowej** (zaokrąglenie _half-up_, bez `float`/`double`):
   ```text
   finalGain = (baseGain * (100 + percentDelta) + 50) / 100
   ```

**Dlaczego to działa identycznie w Javie i Darcie?**
SHA-256, odczyt big-endian 32-bit i dzielenie całkowite są jednoznacznie zdefiniowane na każdej platformie — eliminuje to różnice implementacyjne generatorów `Random` oraz błędy zaokrągleń liczb zmiennoprzecinkowych.

### 4.4. Algorytm levelowania (`PetLevelCalculator`)

Pole `experience` przechowuje XP zdobyte **na bieżącym poziomie** (nie skumulowane od zera).

1. Próg wymagany do awansu z poziomu `level` na `level + 1`:
   ```text
   requiredXp(level) = baseXpToLevelUp + (level - 1) * xpStepPerLevel
   ```
   _(domyślnie: poziom 1 → `100`, poziom 2 → `150`, poziom 3 → `200` itd.)._
2. Dodanie `xpGain`:
   - `xp = currentExperience + xpGain`
   - W pętli `while (xp >= requiredXp(level))`: odejmij `requiredXp(level)` od `xp` i zwiększ `level` o `1`. Pętla obsługuje wielokrotny awans przy pojedynczej akcji.

---

## 5. Parametry konfiguracyjne (`kaucjusz.pet.*`)

Wszystkie parametry są konfigurowalne w `application.yml` (`PetProperties`) i przekazywane klientowi w polu `config` odpowiedzi `GET /api/pet` oraz `POST /api/pet/sync`:

| Parametr                | Domyślna wartość | Opis                                                                        |
| :---------------------- | :--------------: | :-------------------------------------------------------------------------- |
| `gracePeriodMinutes`    |       `30`       | Czas po interakcji bez spadku statystyk (min)                               |
| `tickMinutes`           |       `15`       | Interwał jednego ticku decayu po karencji (min)                             |
| `hungerDecayPerTick`    |       `1`        | Spadek głodu na jeden tick                                                  |
| `moodDecayEveryNTicks`  |       `2`        | Co ile ticków spada humor (gdy pet nie jest głodny)                         |
| `hungryMoodThreshold`   |       `30`       | Próg głodu poniżej którego humor spada co każdy tick i pet ma stan `HUNGRY` |
| `maxDecayTicks`         |      `500`       | Maksymalna liczba ticków liczona w jednej symulacji                         |
| `feedCostPoints`        |       `20`       | Koszt jednego karmienia w punktach                                          |
| `feedBaseHungerGain`    |       `25`       | Bazowy przyrost głodu (przed wariancją RNG)                                 |
| `feedBaseMoodGain`      |       `10`       | Bazowy przyrost humoru (przed wariancją RNG)                                |
| `feedBaseXpGain`        |       `20`       | Bazowy przyrost XP (przed wariancją RNG)                                    |
| `rngVariancePercent`    |       `10`       | Zakres wariancji RNG (`±%`)                                                 |
| `baseXpToLevelUp`       |      `100`       | XP wymagane do awansu z poziomu 1 na 2                                      |
| `xpStepPerLevel`        |       `50`       | Przyrost progu XP na każdy kolejny poziom                                   |
| `maxOfflineHours`       |       `48`       | Maksymalny wiek akcji offline akceptowany przez serwer (h)                  |
| `maxFutureDriftSeconds` |      `120`       | Tolerancja rozjazdu zegara klienta do przodu (s)                            |
| `maxSyncBatchSize`      |       `50`       | Maksymalna liczba akcji w jednej paczce sync                                |

---

## 6. Przepływ po stronie klienta (Flutter)

1. **Start aplikacji / odświeżenie:** wywołaj `GET /api/pet` i zapisz odpowiedź (w tym `rngSeed`, `actionSeq`, `config` i bazowe statystyki) w lokalnym cache.
2. **Wyświetlanie na ekranie:** cyklicznie wyliczaj `currentHunger`, `currentMood` i `moodState` lokalnie przez kalkulator decayu względem bieżącego czasu UTC.
3. **Kliknięcie „Nakarm” (online i offline):**
   - Wygeneruj `operationId = UUID v4`, zapisz `clientTimestamp = nowUtc` (przycięty do sekund) i `expectedSeq = localActionSeq`.
   - Lokalnie zastosuj decay, odejmij `feedCostPoints`, przelicz RNG (`rngSeed + ":" + expectedSeq + ":" + stat`), zaktualizuj lokalnego peta i zwiększ `localActionSeq++`.
   - Zapisz akcję w trwałej kolejce FIFO na urządzeniu.
4. **Synchronizacja:** jeśli jest sieć i kolejka nie jest pusta, wyślij ją do `POST /api/pet/sync`:
   - Usuń z lokalnej kolejki wszystkie ID z `appliedOperationIds` oraz `rejectedOperations`.
   - Nadpisz lokalny stan peta i saldo punktów obiektami `pet` i `balance` z odpowiedzi serwera.
   - Jeśli żądanie nie dotarło (timeout / brak sieci) — **nie usuwaj akcji z kolejki** i ponów je z tymi samymi `operationId` (idempotencja po stronie serwera gwarantuje brak podwójnego pobrania punktów).

## 7. Licznik sekwencji (`actionSeq`) — rola, działanie i uzasadnienie

Pole `actionSeq` (kolumna `pets.action_seq`, typ `BIGINT` / `Long`) to monotoniczny licznik kolejnych udanych akcji wykonanych na pecie (`0, 1, 2, 3…`). Pełni jednocześnie funkcję **numeru wersji stanu peta** oraz **numeru kolejnego rzutu kością** dla deterministycznego RNG.

### 7.1. Trzy role `actionSeq`

1. **Zmienność i powtarzalność losowań RNG:**
   - Każda kolejna akcja generuje inny wynik wariancji `±10%`, ponieważ `actionSeq` stanowi część wejścia do skrótu `SHA-256` (`<rngSeed>:<actionSeq>:<statName>`).
   - Ponieważ klient offline i backend podczas synchronizacji operują na tym samym `rngSeed` oraz tym samym numerze `actionSeq`, oba środowiska wyliczają identyczne przyrosty statystyk.
2. **Kontrola wersji i wykrywanie konfliktów (_Optimistic Concurrency_):**
   - W każdej akcji klient przesyła `expectedSeq` — deklarację wersji stanu, na jakiej akcja została wykonana.
   - Jeśli w międzyczasie stan peta został zmieniony z innego urządzenia (np. na serwerze `actionSeq` wzrosło z `3` do `4`), opóźnione żądanie z `expectedSeq = 3` zostaje odrzucone z kodem `SEQUENCE_MISMATCH`, a klient nadpisuje swój przestarzały stan odpowiedzią serwera.
3. **Gwarancja kolejności i spójności paczki offline (FIFO):**
   - Kolejne akcje w paczce muszą mieć następujące po sobie numery (`N, N+1, N+2…`), co gwarantuje, że żadna operacja po drodze nie wypadła ani nie zmieniła kolejności.
   - Przy błędzie w środku paczki (np. `INSUFFICIENT_POINTS` dla `N+1`) licznik `pet.actionSeq` zatrzymuje się na `N+1`, dzięki czemu kolejne akcje (`N+2…`) automatycznie otrzymują `SEQUENCE_MISMATCH` i nie wykonują się na niespójnym stanie.

### 7.2. Jak działa w cyklu życia akcji

1. Przy pobraniu stanu (`GET /api/pet`) klient otrzymuje aktualne `actionSeq` (np. `3`).
2. Przy kliknięciu „Nakarm” (online lub offline) klient używa `seq = 3` do wyliczenia RNG, wpisuje `expectedSeq = 3` do kolejki i lokalnie podbija swój licznik na `4`.
3. Podczas `POST /api/pet/sync` backend (pod pesymistyczną blokadą `User → Pet`) sprawdza `expectedSeq == pet.actionSeq`:
   - **zgodność:** wykonuje akcję z użyciem `seq = 3` i **sam** inkrementuje `pet.actionSeq` do `4` w bazie;
   - **niezgodność:** odrzuca akcję jako `SEQUENCE_MISMATCH` i zwraca aktualny stan serwera.
4. Klient nigdy nie nadpisuje wartości `actionSeq` na serwerze — wyłącznym właścicielem licznika jest backend.

### 7.3. Dlaczego zastosowano taki projekt?

| Pytanie projektowe                                                     | Uzasadnienie                                                                                                                                                                                                                                                           |
| :--------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Dlaczego `actionSeq`, a nie sam `rngSeed`?**                         | Hashowanie samego `rngSeed` dawałoby za każdym razem identyczny wynik — gracz przy każdym karmieniu dostawałby zawsze to samo XP.                                                                                                                                      |
| **Dlaczego nie `operationId` (UUID) jako wejście do RNG?**             | `operationId` generuje klient. Gdyby RNG zależało od UUID, atakujący mógłby lokalnie wygenerować setki UUID i wysyłać wyłącznie te dające `+10%` (_RNG mining_). `actionSeq` jest narzucone przez serwer i nie da się go wybierać ani przeskoczyć.                     |
| **Dlaczego nie `clientTimestamp` jako wejście do RNG?**                | Analogicznie: atakujący mógłby przesuwać `clientTimestamp` o kilka sekund w oknie tolerancji, aby trafiać maksymalny bonus `+10%`.                                                                                                                                     |
| **Po co jednocześnie `operationId` i `actionSeq`?**                    | Rozwiązują rozłączne problemy: **`operationId`** zapewnia idempotencję na warstwie sieci (ponowienie tego samego requestu po zerwanym połączeniu nie odejmie punktów drugi raz), natomiast **`actionSeq`** pilnuje spójności wersji, kolejności FIFO i uczciwości RNG. |
| **Dlaczego licznik rośnie w nieskończoność i nigdy się nie resetuje?** | Reset do `0` powtarzałby stare wyniki RNG i mógłby przepuścić opóźnione akcje ze starej kolejki. Typ `BIGINT` (`Long`) mieści ponad `9 × 10¹⁸` operacji, więc praktycznie nie może się przepełnić.                                                                     |

### 7.4. Ochrona przed powtórzeniem `actionSeq`

Próba ponownego użycia tego samego numeru sekwencji jest blokowana w każdym scenariuszu:

- **Stare `expectedSeq` w kolejnym żądaniu:** `pet.actionSeq` zostało już zwiększone na serwerze → `SEQUENCE_MISMATCH`.
- **Dwie akcje z tym samym `expectedSeq` w jednej paczce:** z tym samym `operationId` druga jest pomijana jako idempotentny duplikat (`seenInBatch`); z różnymi `operationId` pierwsza podbija `pet.actionSeq`, więc druga odpada jako `SEQUENCE_MISMATCH`.
- **Równoległe żądania z tym samym `expectedSeq`:** pesymistyczny lock (`PESSIMISTIC_WRITE`) szereguje transakcje — pierwsze żądanie podbija `pet.actionSeq`, drugie po zwolnieniu blokady otrzymuje `SEQUENCE_MISMATCH`.
