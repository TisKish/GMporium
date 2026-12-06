# GMporium
A personalized system that tracks elements of a TTRPG. Built as a means to consolidate many different tools into one place. </br>
Currently only keeps track of inventory and equipment for an in-person DnD 5.5e table

# Run the App
First terminal, not in /backend or /frontend:
- `docker compose up -d`

In a git bash terminal cd to /backend
- ./mvnw spring-boot:run

In a seperate terminal cd to /frontend
- npx vite
- navigate to the provided url

** For temporary local hosting, use:
   `npm run dev -- --host`
- npx vite --host
- ipconfig
- Players should navigate to "http://your IP:5173"

# Editing Item Tags in the Database
-- DBeaver has no tag-picker for a many-to-many table, so the grid
-- editor really is one row per tag. This is the shortcut instead:
-- ONE statement attaches ALL of an item's tags at once, and it uses
-- NAMES instead of numeric ids, so you never look up an id.
--
-- Run these in the SQL editor while connected to the gmporium
-- database (Alt+X runs the whole script, or select one statement
-- and press Ctrl+Enter to run just that one).
--
-- HOW IT WORKS, IN PLAIN ENGLISH
-- ------------------------------
-- The SELECT finds the item's id by its name, finds each tag's id
-- by its name, and pairs them up. The INSERT writes one row per
-- pair into catalog_item_tags. ON CONFLICT DO NOTHING means running
-- the same statement twice is safe: pairs that already exist are
-- skipped instead of erroring.
--
-- ONE GOTCHA: names must match EXACTLY, including case. If a tag is
-- stored as 'Simple Melee' and you write 'simple melee', that tag
-- is silently skipped (no error, it just doesn't land). Run the
-- "what tags exist" query at the bottom first if you are unsure,
-- and check the result with the "what tags does this item have"
-- query after.

-- -----------------------------------------------------------------
-- EXAMPLE: Dagger gets simple melee, finesse, light, piercing.
-- Copy this block, change the item name and the tag list, run it.
-- -----------------------------------------------------------------
INSERT INTO catalog_item_tags (catalog_item_id, tag_id)
SELECT c.id, t.id
FROM catalog_items c
CROSS JOIN tags t
WHERE c.name = 'Dagger'
  AND t.name IN ('simple melee', 'finesse', 'light', 'piercing')
ON CONFLICT DO NOTHING;

-- Check what landed on the Dagger:
SELECT t.name
FROM catalog_item_tags ct
JOIN tags t ON t.id = ct.tag_id
JOIN catalog_items c ON c.id = ct.catalog_item_id
WHERE c.name = 'Dagger'
ORDER BY t.name;

-- -----------------------------------------------------------------
-- TEMPLATE: copy this for the next item, change the two lines.
-- -----------------------------------------------------------------
-- INSERT INTO catalog_item_tags (catalog_item_id, tag_id)
-- SELECT c.id, t.id
-- FROM catalog_items c
-- CROSS JOIN tags t
-- WHERE c.name = '<item name>'
--   AND t.name IN ('<tag 1>', '<tag 2>', '<tag 3>')
-- ON CONFLICT DO NOTHING;

-- -----------------------------------------------------------------
-- WHAT TAGS EXIST (run this first if a tag does not seem to land):
-- -----------------------------------------------------------------
SELECT id, name FROM tags ORDER BY name;

-- -----------------------------------------------------------------
-- SAME TRICK FOR AN ITEM IN A CHARACTER'S INVENTORY, not the catalog.
-- Inventory items are NOT unique by name (two characters can each
-- own a Dagger), so you also have to say whose it is: replace
-- 'uri' with the character's owner username (uri, etsuko, jelly,
-- odessa), and the item name with the one you mean.
-- -----------------------------------------------------------------
-- INSERT INTO inventory_item_tags (item_id, tag_id)
-- SELECT i.id, t.id
-- FROM inventory_items i
-- CROSS JOIN tags t
-- JOIN characters ch ON ch.id = i.character_id
-- WHERE i.name = '<item name>'
--   AND ch.owner_username = 'uri'
--   AND t.name IN ('<tag 1>', '<tag 2>')
-- ON CONFLICT DO NOTHING;


# GMporium — SETUP

**Stack:** Spring Boot (Java 17) + JPA/Hibernate + H2 · React (Vite).

---

## 0. Prerequisites (install once)

1. **Java 17+** — [Eclipse Temurin 17](https://adoptium.net/temurin/releases/?version=17)
   (download the installer for your OS, take all defaults). Verify:
   `java -version`
2. **Node 18+** — [nodejs.org](https://nodejs.org/) (LTS installer). Verify:
   `node -v`
3. **An IDE** — IntelliJ IDEA Community (best Spring support) or VS Code
   with the Java + Spring extensions.
4. **Git** (optional but recommended) — init a repo in this folder on day one.

> The Maven wrapper (`mvnw` / `mvnw.cmd`) is already in `backend/`, so you
> don't need to install Maven separately — the wrapper downloads it on
> first run.

---

## 1. Backend — Spring Boot API

### 1a. How this project was created (so you can reproduce it)

On [start.spring.io](https://start.spring.io), the settings were:

| Setting      | Value                                                        |
|--------------|--------------------------------------------------------------|
| Project      | Maven                                                        |
| Language     | Java                                                         |
| Spring Boot  | 4.x (whatever's default — 3.x concepts are identical)        |
| Group        | com.kish                                                     |
| Artifact     | partysheets                                                  |
| Packaging    | Jar, Java 17                                                 |
| Dependencies | Spring Web, Spring Data JPA, H2 Database, Spring Security, Validation |

Click Generate, unzip, open the folder in your IDE. That's the entire
"project setup" step — no manual config needed to start.

### 1b. Tour of the code

```
src/main/java/com/kish/partysheets/
├── PartysheetsApplication.java   # entry point, nothing to change
├── model/                        # JPA entities = your database tables
│   ├── PlayerCharacter.java      # the character sheet (named PlayerCharacter
│   │                             #   because java.lang.Character already exists)
│   ├── AbilityScores.java        # @Embeddable: six scores live as columns
│   │                             #   on the character's own row, no extra table
│   ├── TrackedResource.java      # spell slots, ki, Wild Shape… (generic by design)
│   └── InventoryItem.java        # inventory lines
├── repository/                   # Spring Data interfaces — no implementation needed
│   ├── CharacterRepository.java  # JpaRepository gives you save/findAll/delete free
│   ├── ResourceRepository.java
│   └── ItemRepository.java
├── service/
│   ├── CharacterService.java     # ALL business rules + @Transactional boundaries
│   └── CharacterNotFoundException.java
├── web/
│   ├── CharacterController.java  # REST endpoints, thin by design
│   ├── ResourceController.java
│   ├── Requests.java             # request-body DTOs as records (+ validation)
│   └── RestExceptionHandler.java # exceptions -> HTTP statuses, one place
└── config/
    ├── SecurityConfig.java       # HTTP Basic, in-memory users, DM vs PLAYER roles
    └── SeedData.java             # seeds your actual party on first boot
src/main/resources/
└── application.properties        # H2 config + H2 console switch
src/test/java/com/kish/partysheets/
└── CharacterServiceTest.java      # service tests against real H2
```

**The three layers and why they're separate** (interviewers ask this):

- **Controller** — speaks HTTP: parse request, call service, return result.
  Zero business logic, which is what makes the next layer testable.
- **Service** — business rules and transactions. `@Transactional` on
  `applyDamage` means the read-modify-write is one DB transaction, and the
  `@Version` field on the character turns concurrent HP edits into a clean
  409 ("refresh and retry") instead of silently losing someone's update.
- **Repository** — Spring Data JPA interfaces. You write the interface;
  Spring generates the implementation, including query methods like
  `findByOwnerUsername` derived from the method name.

### 1e. Run the tests

```bash
./mvnw test     # Windows: mvnw.cmd test
```

`CharacterServiceTest` runs against real H2 (no mocks): HP math, the
never-below-zero / never-above-max clamps, long rest refills, and the
not-found path. `@Transactional` on each test rolls back, so tests never
pollute each other.

---

## 2. Frontend — React sheet UI

### 2a. How it was created

```bash
npm create vite@latest frontend -- --template react
cd frontend
npm install
```

(Vite is the standard React scaffolding; `npm run dev` starts it.)

### 2b. Tour of the code

```
src/
├── main.jsx            # entry point (Vite default, untouched)
├── api.js              # every backend call lives here; Basic-auth header attached
├── App.jsx             # login form -> character tabs -> selected sheet
├── CharacterSheet.jsx  # the sheet: HP bar, damage/heal, resources, inventory
└── index.css           # dark-table styling (cosmetic, not the point)
```

`vite.config.js` proxies `/api/*` to `http://localhost:8080`, so the React
app uses relative fetch paths and there's no CORS to configure.

**The key pattern:** every mutation (`api.damage(...)`, …) returns the
updated character, and `App.jsx` swaps it into state by id. No refetch
needed, no stale UI.

### 2c. Run it

```bash
cd frontend
npm run dev
```

Open http://localhost:5173, log in as `dm` / `dm`, click through the four
sheets. Damage Uri, spend a Wild Shape on Jelly, long-rest the party.

---

## 3. How it fits together (the request flow)

```
React (5173) --fetch /api/characters/1/damage--> Vite proxy
  --> Spring Security (is dm:dm valid? is this endpoint allowed?)
  --> CharacterController.damage() (parse JSON -> call service)
  --> CharacterService.applyDamage() (@Transactional: read, clamp, write)
  --> CharacterRepository (Hibernate -> H2)
  <-- updated character JSON flows back up, React swaps it into state
```

If something breaks, this chain tells you where to look: network tab ->
controller -> service -> repository -> DB.

---

## 4. Inventory: equipment doll + backpack (built 2026-10-27)

The MVP focus after the scaffold: inventory players actually touch every
session, split across two tabs on the character sheet.

**Model** (`model/`): `InventoryItem` gained `category` (enum: WEAPON,
ARMOR, CONSUMABLE, GEAR, TOOL, TREASURE, MISC), `weight` per unit in lb,
`rarity` (COMMON to LEGENDARY, presentational only), and `equippedSlot`
(enum, nullable). There is no separate `equipped` boolean: non-null slot
is exactly what equipped means, so the two can never drift apart.
`PlayerCharacter` exposes two derived, unstored properties:
`carryingCapacity` (STR x 15) and `totalWeight` (sum of weight x quantity).

**Rules** (`CharacterService`): only WEAPON, ARMOR and TREASURE are
equippable, each to a fixed slot set (ARMOR includes OFF_HAND so shields
have a home; TREASURE covers neck + rings). Equipping into an occupied
slot swaps the old item back to the backpack instead of deleting it.
Using a consumable decrements quantity and removes the stack at zero.
Every item mutation returns the updated character, matching the app's
existing UI convention. Slot compatibility is enforced server-side; the
frontend's equip dropdown mirrors the same map for display only.

**Endpoints** (`ItemController`): POST `/api/items/{id}/equip` (body:
`{slot}`), POST `/api/items/{id}/unequip`, POST `/api/items/{id}/use`,
DELETE `/api/items/{id}` (drop), POST `/api/characters/{id}/items` (add,
returns the updated character). The old item-delete in
`ResourceController` moved here with the same path.

**UI** (`EquipmentPanel.jsx`, `InventoryPanel.jsx`): the Equipment tab is
a paper doll, slots arranged around a portrait, click an equipped item to
unequip it. The Inventory tab is the backpack grid (equipped items are
excluded, they live on the doll) with category filter tabs and counts,
search, sort by name/weight/quantity, a click-to-open detail pane with
equip (slot picker), use, and drop actions, and a weight bar that turns
red past capacity.

**Tests** (`InventoryServiceTest.java`): equip, equip-swap, incompatible
slot rejection, unequip, consumable decrement + removal at zero,
non-consumable use rejection, add defaults, capacity and weight math.

**Deferred, deliberately:** two-handed weapons blocking the off-hand slot
(the slot map has no notion of it yet); stack splitting; item value/gold.

---

## 5. Your next build tasks (in order — each is 1–2 sessions)

1. **Real stats.** `SeedData.java` has placeholder ability scores/HP —
   replace with your party's actual numbers (or fix them in the UI once
   task 3 exists).
2. **Character creation form** (React, DM only) — POSTs to the existing
   `/api/characters` endpoint. The backend's ready; it's UI-only work.
3. **Edit max HP / ability scores in the UI** — needs a `PUT
   /api/characters/{id}` endpoint (write it — 10 lines mirroring the
   existing ones).
4. **Controller tests** — `@WebMvcTest(CharacterController.class)` with
   `@MockitoBean CharacterService`: assert 404s, 403s, validation 400s
   without booting the whole app. (Your Baeldung Mockito refresher
   applies directly here.)
5. **DM dashboard** — one screen with all four characters' HP bars and
   conditions at a glance. This is what you'll actually use at the table.
6. **Real auth** — replace HTTP Basic + in-memory users with a login form,
   sessions, and a users table. (Biggest single interview topic on this
   list — Spring Security form login.)
7. **Postgres** — run it in Docker, swap the H2 URL in
   `application.properties`, change `ddl-auto` to `validate` + write a
   real migration. Data finally survives restarts.
8. **Deploy** — backend on fly.io or Render (free tier), frontend on
   Vercel/Netlify. A live URL you can put on your resume.
9. **Phase 2** — initiative tracker, dice roller. Only after 1–8.

---

## 6. Interview cheat sheet (what each piece demonstrates)

| Piece | What you can now talk about |
|---|---|
| Entities + `@OneToMany`/`@Embedded` | relational modeling, embeddables vs entities, why `PlayerCharacter` not `Character` |
| Repositories | Spring Data query derivation, what the framework generates for you |
| `@Transactional` + `@Version` | transaction boundaries, optimistic locking, lost-update problem |
| Controllers + DTO records | thin controllers, why records for requests, Bean Validation |
| `RestExceptionHandler` | clean API error contracts, no stack traces to clients |
| SecurityConfig | HTTP Basic vs sessions, role-based access, password hashing (BCrypt) |
| SeedData | `CommandLineRunner`, idempotent seeding |
| Tests | testing against real DB, rollback, behavior specs |
| React + proxy | same-origin API calls, state update by id |

Likely questions this project arms you for: "Tell me about a project you
built." "How do you handle concurrent updates?" "Where do you put business
logic and why?" "How did you model X?" "Walk me through a request."

---