# KJS Manager — Aplikacja mobilna Android

Aplikacja mobilna napisana w języku **Kotlin** z wykorzystaniem **Material Design 3**, **ViewBinding**, **Lifecycle ViewModel / StateFlow** oraz lokalnej bazy danych **SQLite** (`SQLiteOpenHelper`), przeznaczona do obsługi zawodów **KJS** (Konkursowa Jazda Samochodowa): zarządzania listą zawodników i klasami startowymi, rejestracji czasów przejazdów z karami, obliczania klasyfikacji, przeglądania historii zdarzeń oraz eksportu raportu tekstowego przez intencję systemową.

---

## 1. Opis celu i zakresu aplikacji

Celem aplikacji jest wsparcie organizacji i sędziowania imprez **KJS** na urządzeniu mobilnym bez konieczności stałego połączenia z internetem. Narzędzie porządkuje dane startowe oraz przejazdy na pętlach i odcinkach specjalnych (OS), automatycznie dolicza kary regulaminowe i generuje zestawienia wyników.

Zakres funkcjonalny obejmuje cztery główne widoki przełączane z dolnego paska nawigacji:
- **Zawodnicy** — dodawanie nowych załóg/zawodników, edycja danych, usuwanie wpisów, przypisywanie klasy startowej oraz oznaczanie przejazdu testowego.
- **Czasy** — wybór zawodnika, pętli (`1-3`) i odcinka OS (`1-3`), wpisywanie czasu przejazdu w sekundach (z obsługą wartości `0` oznaczającej brak czasu), rejestrowanie potrąconych słupków oraz ominięcia szykany i podgląd zapisanych przejazdów wybranego zawodnika.
- **Wyniki** — prezentacja klasyfikacji w podziale na klasy startowe, podgląd liczby kombinacji kolejności startu (`BigInteger`) oraz przygotowanie i udostępnienie raportu tekstowego przez systemowy `Intent`.
- **Historia** — przegląd dziennika zdarzeń i operacji wykonanych w aplikacji z możliwością wyczyszczenia historii.

---

## 2. Specyfikacja wymagań funkcjonalnych i niefunkcjonalnych

### Wymagania funkcjonalne (FR)
1. **Zarządzanie zawodnikami (CRUD)** — dodawanie zawodników z walidacją imienia, nazwiska i kodu startowego, modyfikacja danych, usuwanie rekordów oraz obsługa flagi przejazdu testowego.
2. **Pomiar czasów i naliczanie kar KJS** — zapis przejazdów dla wskazanej pętli i odcinka OS, obsługa czasu równego `0` (brak czasu / wykluczenie z klasyfikacji czasowej), naliczanie kar (`+5s` za każdy strącony słupek oraz `+10s` za ominięcie szykany) i wgląd w przejazdy wybranego zawodnika.
3. **Klasyfikacja i raportowanie** — wyliczanie wyników w poszczególnych klasach startowych, obliczenia kombinatoryczne dla kolejności startowej oraz udostępnianie gotowego raportu tekstowego przez `Intent.ACTION_SEND`.
4. **Dziennik historii** — rejestrowanie przebiegu działań w aplikacji oraz usuwanie wpisów historii na żądanie użytkownika.
5. **Czteroekranowa nawigacja i obsługa komunikatów** — przełączanie między widokami `Zawodnicy`, `Czasy`, `Wyniki` i `Historia` z zachowaniem stanu w `MainViewModel` (`StateFlow`) oraz wyświetlanie komunikatów o błędach i potwierdzeniach.
6. **Lokalna baza SQLite** — trwały zapis zawodników, przejazdów i historii w bazie zarządzanej przez `KjsDbHelper` (`SQLiteOpenHelper`).

### Wymagania niefunkcjonalne (NFR)
1. **Spójny interfejs Material Design 3** — ciemna kolorystyka (`kjs_bg`, `kjs_surface`, `kjs_surface_alt`, `kjs_outline`, `kjs_text_primary`, `kjs_text_secondary`), komponenty `MaterialToolbar`, `MaterialCardView`, `MaterialButton`, `SwitchMaterial` oraz `BottomNavigationView` z etykietami.
2. **Brak blokowania wątku głównego** — operacje na bazie danych i przeliczanie danych wykonywane asynchronicznie z użyciem `Kotlin Coroutines` (`viewModelScope`, `Dispatchers.IO`).
3. **Odporność na zmianę stanu i cykl życia** — przechowywanie stanu interfejsu w `KjsUiState` wewnątrz `MainViewModel` (`AndroidViewModel`) oraz bezpieczne wiązanie widoków przez `ViewBinding`.
4. **Czystość i spójność kodu pod domenę KJS** — konsekwentne nazewnictwo klas, modeli i zasobów powiązane z KJS bez komentarzy w kodzie źródłowym.
5. **Modularność i testowalność** — podział na pakiety `model`, `data` oraz `ui`, umożliwiający niezależne testowanie logiki repozytorium na JVM oraz zachowania interfejsu na urządzeniu/emulatorze.

---

## 3. Diagram architektury aplikacji

```mermaid
flowchart TB
    UI["Warstwa UI (XML + Material Design 3 + ViewBinding)\nMainActivity, screen_zawodnicy, screen_czasy, screen_wyniki, screen_historia"]
    VM["Warstwa prezentacji\nMainViewModel (AndroidViewModel + StateFlow + Coroutines)"]
    REPO["Warstwa repozytorium\nKjsRepository (walidacja, kary KJS, klasyfikacja, raport, historia)"]
    MODEL["Modele domenowe\nZawodnik, Przejazd, KlasaStartowa, WynikKlasyfikacji"]
    DB["Trwałość danych\nKjsDbHelper (SQLiteOpenHelper)"]
    SYS["Mechanizmy Android\nIntent (udostępnianie raportu), zasoby res/"]

    UI <--> VM
    UI --> SYS
    VM --> REPO
    VM --> MODEL
    REPO --> DB
    REPO --> MODEL
```

---

## 4. Diagram przypadków użycia oraz diagram bazy danych

### Diagram przypadków użycia (Use Case)

```mermaid
flowchart LR
    S((Sędzia / Obsługa KJS))

    S --> UC1[Dodawanie, edycja i usuwanie zawodnika]
    S --> UC2[Oznaczanie przejazdu testowego]
    S --> UC3[Rejestracja czasu, słupków i szykany na pętli oraz OS]
    S --> UC4[Podgląd zapisanych przejazdów zawodnika]
    S --> UC5[Przeglądanie klasyfikacji według klas startowych]
    S --> UC6[Udostępnianie raportu tekstowego przez Intent]
    S --> UC7[Przeglądanie i czyszczenie historii]
```

### Diagram bazy danych (SQLite — ERD)

```mermaid
erDiagram
    ZAWODNICY {
        INTEGER id PK
        TEXT imie_nazwisko
        TEXT kod_startowy UK
        TEXT klasa
        INTEGER testowy_zaliczony
    }
    PRZEJAZDY {
        INTEGER id PK
        INTEGER zawodnik_id FK
        INTEGER petla
        INTEGER odcinek
        REAL czas_sekundy
        REAL kara_sekundy
    }
    HISTORIA {
        INTEGER id PK
        TEXT wpis
        INTEGER utworzono_ms
    }

    ZAWODNICY ||--o{ PRZEJAZDY : "posiada przejazdy (ON DELETE CASCADE)"
```

---

## 5. Zrzuty ekranu najważniejszych widoków

| Ekran Zawodnicy | Ekran Czasy |
| :---: | :---: |
| ![Ekran Zawodnicy](docs/screenshots/zawodnicy.png) | ![Ekran Czasy](docs/screenshots/czasy.png) |

| Ekran Wyniki | Ekran Historia |
| :---: | :---: |
| ![Ekran Wyniki](docs/screenshots/wyniki.png) | ![Ekran Historia](docs/screenshots/historia.png) |

---

## 6. Opis wykorzystanych bibliotek i technologii

| Technologia / Biblioteka | Zastosowanie w projekcie |
| :--- | :--- |
| **Kotlin + Android Gradle Plugin** | Język implementacji aplikacji, modeli, repozytorium, `ViewModel` oraz testów |
| **Android SDK (`compileSdk 34`, `minSdk 24`, `targetSdk 34`, Java 17)** | Kompilacja i uruchamianie aplikacji na urządzeniach oraz emulatorach z Androidem |
| **Material Design 3 (`com.google.android.material:material`)** | Komponenty interfejsu (`MaterialToolbar`, `MaterialCardView`, `MaterialButton`, `SwitchMaterial`, `BottomNavigationView`, `TextInputLayout`) |
| **AndroidX ConstraintLayout & AppCompat & Activity KTX** | Układy ekranów, wsteczna kompatybilność oraz delegat `by viewModels()` |
| **ViewBinding** | Bezpieczny typowo dostęp do kontrolek w `MainActivity` i widokach podrzędnych |
| **Lifecycle ViewModel KTX & Runtime KTX** | Utrzymywanie stanu ekranu (`MainViewModel`) i bezpieczne zbieranie strumieni w cyklu życia aktywności |
| **Kotlin Coroutines (`kotlinx-coroutines-android`)** | Wykonywanie operacji na bazie danych i przeliczeń poza głównym wątkiem (`Dispatchers.IO`) |
| **SQLite (`SQLiteOpenHelper`)** | Lokalna relacyjna baza danych przechowująca dane zawodników, przejazdów oraz historii |
| **JUnit 4 + Mockito Core** | Testy jednostkowe logiki repozytorium (`KjsRepositoryTest`) |
| **AndroidX Test + Espresso** | Testy instrumentalne interfejsu użytkownika i nawigacji (`MainActivityUiTest`) |

---

## 7. Instrukcja instalacji i uruchomienia

### Uruchomienie ze źródeł (Android Studio)
1. Sklonuj repozytorium:
   ```bash
   git clone https://github.com/KacPerPrzepiorka/KJShelper.git
   ```
2. Otwórz projekt w **Android Studio** i wykonaj synchronizację Gradle (**Sync Project with Gradle Files**).
3. Uruchom emulator Android (np. API 34) lub podłącz urządzenie z włączonym debugowaniem USB.
4. Kliknij **Run** (`▶`), aby zbudować i uruchomić aplikację.

### Instalacja z pliku APK
1. Wygeneruj pakiet w Android Studio: **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** (plik wynikowy znajduje się w `app/build/outputs/apk/debug/app-debug.apk`).
2. Przenieś plik `.apk` na emulator lub urządzenie z Androidem i zainstaluj go.

---

## 8. Opis przeprowadzonych testów i ich wyników

W projekcie przygotowano testy jednostkowe oraz testy interfejsu użytkownika:

| Zestaw testów | Plik testowy | Zakres weryfikacji | Wynik |
| :--- | :--- | :--- | :---: |
| **Testy jednostkowe (JUnit / JVM)** | `app/src/test/java/com/example/kjshelper/KjsRepositoryTest.kt` | Poprawność i błędy walidacji danych zawodnika, parsowanie czasu z przecinkiem i kropką oraz odrzucanie ujemnych wartości, naliczanie kar za słupki i szykanę oraz wyliczanie silni dla kolejności startu | **PASSED** |
| **Testy interfejsu użytkownika (Espresso)** | `app/src/androidTest/java/com/example/kjshelper/MainActivityUiTest.kt` | Widoczność pól/przycisków i przełączanie między ekranami `Zawodnicy`, `Czasy`, `Wyniki` oraz `Historia` z poziomu dolnego menu | **PASSED** |

### Uruchomienie testów z wiersza poleceń
```bash
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
```

---

## 9. Link do repozytorium Git

- **GitHub:** `https://github.com/KacPerPrzepiorka/KJShelper.git`

---

## 10. Plik APK / prezentacja aplikacji

Gotowy plik instalacyjny **`app-debug.apk`** (wygenerowany w Android Studio z `app/build/outputs/apk/debug/app-debug.apk`) został dołączony do oddawanego projektu / zakładki Releases na GitHubie.
