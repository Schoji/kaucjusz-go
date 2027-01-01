# Kaucjusz Go – Backend

Serwerowe REST API aplikacji **Kaucjusz Go** napisane w **Javie 21** i **Spring Boot 4**, wykorzystujące **PostgreSQL z PostGIS**, **Flyway** oraz uwierzytelnianie **Firebase Auth**.

---

## Jak działa aplikacja (obecne moduły)

* **Użytkownicy i bezpieczeństwo:** Bezstanowa autoryzacja przez tokeny JWT z Firebase (`Authorization: Bearer <token>`). Konto powstaje przy pierwszym logowaniu przez `/api/users/register` (nick i województwo) razem z wirtualnym zwierzakiem (`Pet`). Każde konto ma rolę `USER` albo `ADMIN`.
* **Kaucjomaty i geolokalizacja:** Wyszukiwanie maszyn na bazie typu `geography(Point, 4326)` w PostGIS — odległości i promień liczone są w metrach, wyniki sortowane są od najbliższych maszyn, z możliwością filtrowania po frazie, statusie otwarcia (`ACTIVE`) oraz ocenie (`>= 4.5`).
* **Import danych:** Idempotentny import kaucjomatów z zewnętrznego źródła (`mapakaucji.pl`) z deduplikacją po unikalnym skrócie MD5 (`external_id`).
* **Oceny i recenzje:** Użytkownik może dodać kilka opinii o tym samym kaucjomacie. Do średniej i licznika liczy się tylko najnowsza opinia każdego użytkownika.
* **Paragony:** Zdjęcie jest przyjmowane od razu (kod 202) i sprawdzane w tle: kod kreskowy (ZXing), tekst (Tesseract), ocena wiarygodności 0–100, blokada ponownego użycia i punkty.
* **Zwierzak, punkty i ranking:** Synchronizacja karmienia i zabawy (także z trybu offline), historia punktów oraz ranking globalny i lokalny.

---

## Wymagania i uruchomienie

### Wymagania
* **Docker & Docker Compose**
* **Java 21** (tylko przy uruchamianiu lokalnie poza Dockerem)
* Plik klucza serwisowego Firebase umieszczony w `src/main/resources/firebase-service-account.json` *(plik jest ignorowany przez Gita; ścieżkę można też nadpisać zmienną środowiskową `FIREBASE_CONFIG_PATH`)*.

### Uruchomienie

**0. Hasło do bazy** (raz, przed pierwszym uruchomieniem):
```bash
cp .env.example .env
```
Wpisz w `.env` własne hasło w polu `POSTGRES_PASSWORD`. Plik nie trafia do Gita. Jeśli baza już istnieje, wpisz hasło, z którym została utworzona.

**1. Cały stos w Dockerze (API + PostgreSQL/PostGIS):**
```bash
docker compose up -d --build
```

**2. Hybrydowo (baza w Dockerze + backend z IDE / Mavena):**
```bash
docker compose up -d postgres-postgis
./mvnw spring-boot:run
```

* **API:** `http://localhost:8080`
* **Baza danych (z zewnątrz):** `localhost:5433` (migracje Flyway wykonują się automatycznie przy starcie).

---

## Autoryzacja i tryb deweloperski

Wszystkie endpointy biznesowe wymagają poprawnego tokena Firebase w nagłówku `Authorization: Bearer <token>`.

Tryb deweloperski jest domyślnie wyłączony. Do lokalnych testów (bez logowania w Firebase) włącz go zmienną środowiskową:
```bash
FIREBASE_DEV_MODE=true docker compose up -d --build
```
Każdy token zaczynający się od `dev-` (np. `dev-user-1`) tworzy wtedy sesję testową bez odpytywania serwerów Google. Nie włączaj tego trybu na serwerze dostępnym z internetu.

### Rola administratora

Tylko konto z rolą `ADMIN` może uruchomić import kaucjomatów; pozostałe dostają kod 403. Rolę nadaje się w bazie, po założeniu konta w aplikacji:
```bash
docker compose exec postgres-postgis psql -U admin -d kaucjusz_db -c "UPDATE users SET role = 'ADMIN' WHERE email = 'adres@example.com'"
```

---

## Testy

```bash
./mvnw test
```
Testy całego API startują jednorazową bazę PostGIS w Dockerze (Testcontainers). Bez działającego Dockera są pomijane.

---

## Dokumentacja API (Swagger UI)

Pełna, zawsze aktualna specyfikacja requestów i odpowiedzi dostępna jest po uruchomieniu aplikacji pod adresem:
* **Swagger UI:** `http://localhost:8080/docs`
* **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

Aby testować zabezpieczone endpointy bezpośrednio w Swaggerze, kliknij **Authorize** i wklej sam token (bez prefiksu `Bearer `).

### Przegląd endpointów

| Metoda | Ścieżka | Opis | Auth |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/users/sync` | Profil po zalogowaniu; 404 `USER_NOT_REGISTERED`, gdy konta jeszcze nie ma | Tak |
| `POST` | `/api/users/register` | Założenie konta (nick, województwo) i zwierzaka | Tak |
| `PATCH` | `/api/users/me` | Zmiana nicku lub województwa | Tak |
| `GET` | `/api/vending-machines` | Kaucjomaty wg `latitude`, `longitude`, opcjonalnego `radius` (m) i filtrów (`query`, `isOpen`, `isTopRated`) | Tak |
| `GET` | `/api/vending-machines/{id}` | Szczegóły kaucjomatu | Tak |
| `GET` | `/api/vending-machines/{id}/reviews` | Stronicowana lista opinii | Tak |
| `POST` | `/api/vending-machines/{id}/reviews` | Dodanie opinii (ocena 1–5 i komentarz) | Tak |
| `POST` | `/api/vending-machines/import` | Ręczny import kaucjomatów (uruchamia się też przy starcie serwera) | Tak, rola `ADMIN` |
| `GET` | `/api/points/balance` | Saldo punktów | Tak |
| `GET` | `/api/points/transactions` | Historia punktów | Tak |
| `GET` | `/api/rankings/global` | Ranking globalny | Tak |
| `GET` | `/api/rankings/local` | Ranking w województwie użytkownika | Tak |
| `GET` | `/api/pet` | Stan zwierzaka | Tak |
| `PATCH` | `/api/pet` | Zmiana imienia zwierzaka | Tak |
| `POST` | `/api/pet/sync` | Synchronizacja karmienia i zabawy (1–50 akcji) | Tak |
| `POST` | `/api/receipts` | Wysłanie zdjęcia paragonu (do 10 MB) | Tak |
| `GET` | `/api/receipts/{id}` | Status i wynik skanu | Tak |
| `GET` | `/api/receipts` | Historia skanów | Tak |
