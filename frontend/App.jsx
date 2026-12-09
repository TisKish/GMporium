import { useState } from "react";
import { Capacitor } from "@capacitor/core";
import {
  IonApp,
  IonButton,
  IonButtons,
  IonCard,
  IonCardHeader,
  IonCardSubtitle,
  IonCardTitle,
  IonContent,
  IonHeader,
  IonInput,
  IonItem,
  IonList,
  IonPage,
  IonText,
  IonTitle,
  IonToolbar,
} from "@ionic/react";
import { api, setCredentials, clearCredentials } from "./api";
import CategoryGrid from "./CategoryGrid";
import CategoryView from "./CategoryView";
import CraftingPanel from "./CraftingPanel";
import EquipmentPanel from "./EquipmentPanel";
import { CATEGORY_LABELS } from "./inventory";

/*
 * WHAT THIS APP IS NOW, IN PLAIN ENGLISH
 * ---------------------------------------
 * GMporium is now strictly an inventory manager. The character sheets,
 * hit points, ability scores, and tracked resources are gone from the
 * screen. The backend still has those endpoints, but nothing in this
 * app calls them anymore, so they are out of the way until and unless
 * you bring sheets back later. The old sheet files
 * (CharacterSheet.jsx, InventoryPanel.jsx) are deleted; the inventory
 * and equipment screens below replace them. EquipmentPanel.jsx is the
 * paper doll, brought back for the Equipment option.
 *
 * THE FLOW, SCREEN BY SCREEN
 * --------------------------
 *   1. Login. Same logins as before (dm / dm, or a player name).
 *   2. Landing. Two options: Inventory and Equipment. Tapping one opens it.
 *   3. Character picker, ONLY for the DM. A player sees one character
 *      (their own), so they skip this step. The DM sees the whole
 *      party, so they pick whose inventory or equipment to open.
 *   4. Category grid. Seven tiles (Weapons, Armor, Consumables, Gear,
 *      Tools, Treasure, Misc). Every item lives on exactly one tile.
 *      The "Add item" button lives here too, on the whole inventory:
 *      it searches the whole catalog at once, each result shows a
 *      chip with the category it will land in, and the item goes to
 *      its own category when added.
 *   5. Category view. The items in that one category, with search,
 *      sort, detail, equip / use / drop. Adding is not done here.
 *   6. Equipment. The paper doll: one box per slot, showing what is
 *      currently worn or held. Tap an equipped item to unequip it,
 *      tap an empty slot to pick something that fits.
 *
 * HOW SCREENS ARE TRACKED
 * -----------------------
 * There is no router in this app. One piece of state, `screen`, holds
 * the name of the screen to show ("landing", "characters",
 * "categories", "category", or "equipment"). Tapping something just
 * changes that word, and the big block at the bottom of this file shows
 * the matching screen. `selectedId` is the character whose inventory
 * or equipment is open, and `selectedCategory` is the category tile
 * that was tapped. `pickerTarget` remembers whether the DM tapped
 * Inventory or Equipment before picking a character. The back button
 * in the header walks one step back up that list.
 */

// Capacitor only: the phone app needs to know where the backend lives
// (your PC's LAN IP on the same Wi-Fi). Web dev never sees this field —
// there the Vite proxy handles it. Saved to localStorage on login, so the
// app remembers the server between launches.
const isNative = Capacitor.isNativePlatform();

export default function App() {
  /*
   * STATE: THE APP'S MEMORY
   * -----------------------
   * Each useState line below is one piece of memory the screen
   * remembers while the app is open. Reading one (for example, user)
   * gives its current value; calling its setter (setUser) changes it
   * and re-renders the screen with the new value.
   * - user: the logged-in username, or null when nobody is logged in.
   * - characters: the characters this user may see, each with its
   *   inventory attached. The DM gets the whole party, a player gets
   *   only their own character. Loaded once, at login.
   * - screen: which screen to show (see the flow list at the top).
   * - pickerTarget: "inventory" or "equipment". Only used by the DM's
   *   character picker, to remember which landing option was tapped.
   * - selectedId: the id of the character whose inventory or equipment
   *   is open. Null until one is picked.
   * - selectedCategory: the category tile that was tapped (for example
   *   "WEAPON"). Null until one is tapped.
   * - form: what is typed into the login form right now (username and
   *   password). Separate from `user`: form is the draft, user is the
   *   confirmed login.
   * - serverUrl: the backend address typed on the phone login screen.
   *   Starts as the saved value from the last login, if there is one.
   * - error: the last login error message, or empty when there is none.
   */
  const [user, setUser] = useState(null);
  const [characters, setCharacters] = useState([]);
  const [screen, setScreen] = useState("landing");
  // Which screen the character picker should open after you pick a
  // character: "inventory" (category grid), "equipment" (paper doll),
  // or "crafting" (recipe book). Only the DM sees the picker, so this
  // only matters for the DM.
  const [pickerTarget, setPickerTarget] = useState("inventory");
  const [selectedId, setSelectedId] = useState(null);
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [form, setForm] = useState({ username: "", password: "" });
  const [serverUrl, setServerUrl] = useState(
    () => localStorage.getItem("apiBase") || ""
  );
  const [error, setError] = useState("");

  /*
   * LOGIN
   * -----
   * Sends the username and password to the backend by asking for the
   * character list. That list doubles as a credentials check: if the
   * login is wrong the backend answers 401 and we show an error.
   * The list the backend returns is already filtered by the
   * per-player rules: the DM gets the whole party, a player gets only
   * their own character. Nothing on this screen decides who sees what.
   * On success we remember the user, store the characters, and show
   * the landing screen.
   */
  async function login(e) {
    e.preventDefault();
    setError("");
    if (isNative) {
      localStorage.setItem("apiBase", serverUrl.trim());
    }
    setCredentials(form.username, form.password);
    try {
      const chars = await api.listCharacters();
      setCharacters(chars);
      setUser(form.username);
      setScreen("landing");
      setSelectedId(null);
      setSelectedCategory(null);
    } catch (err) {
      clearCredentials();
      setError(err.message);
    }
  }

  /*
   * LOGOUT
   * ------
   * Forget the login and every screen choice, and go back to the login
   * form. The next person to pick up the phone starts clean.
   */
  function logout() {
    clearCredentials();
    setUser(null);
    setCharacters([]);
    setScreen("landing");
    setSelectedId(null);
    setSelectedCategory(null);
    setPickerTarget("inventory");
    setForm({ username: "", password: "" });
  }

  /*
   * HANDLECHANGE: SWAP IN AN UPDATED CHARACTER
   * -----------------------------------------
   * Every inventory change (equip, use, drop, add) returns the updated
   * character from the backend. This helper replaces the old copy of
   * that character in the list with the new one, matched by id, so the
   * screen updates without re-fetching the whole list.
   */
  function handleChange(updated) {
    setCharacters((cs) => cs.map((c) => (c.id === updated.id ? updated : c)));
  }

  /*
   * OPEN INVENTORY / OPEN EQUIPMENT (FROM THE LANDING SCREEN)
   * --------------------------------------------------------
   * Both landing options work the same way:
   *   - If you have exactly one character (every player), open that
   *     character's screen straight away. There is nothing to choose.
   *   - If you have more than one (the DM, with the whole party),
   *     show the character picker first. pickerTarget remembers which
   *     option you tapped, so the picker knows where to send you after
   *     you pick a character.
   *   - If you have none, stay on the landing screen. The landing
   *     screen explains that no character is assigned yet.
   */
  function openInventory() {
    if (characters.length === 1) {
      setSelectedId(characters[0].id);
      setScreen("categories");
    } else if (characters.length > 1) {
      setPickerTarget("inventory");
      setScreen("characters");
    }
  }

  function openEquipment() {
    if (characters.length === 1) {
      setSelectedId(characters[0].id);
      setScreen("equipment");
    } else if (characters.length > 1) {
      setPickerTarget("equipment");
      setScreen("characters");
    }
  }

  /*
   * OPEN CRAFTING (FROM THE LANDING SCREEN)
   * --------------------------------------
   * Same as Inventory and Equipment above: one character goes
   * straight to the recipe book, more than one (the DM) gets the
   * character picker first, and pickerTarget remembers "crafting"
   * so the picker knows where to send them.
   */
  function openCrafting() {
    if (characters.length === 1) {
      setSelectedId(characters[0].id);
      setScreen("crafting");
    } else if (characters.length > 1) {
      setPickerTarget("crafting");
      setScreen("characters");
    }
  }

  /*
   * GO BACK (THE HEADER BACK BUTTON)
   * -------------------------------
   * Walk one step back up the flow:
   *   category view -> category grid -> character picker (DM only)
   *   or landing, and equipment -> character picker (DM only) or landing.
   * The button itself is the plain "Back" button in the header below;
   * this function is what it calls when it is tapped.
   */
  function goBack() {
    if (screen === "equipment" || screen === "crafting") {
      setScreen(characters.length > 1 ? "characters" : "landing");
    } else if (screen === "category") {
      setSelectedCategory(null);
      setScreen("categories");
    } else if (screen === "categories") {
      setScreen(characters.length > 1 ? "characters" : "landing");
    } else if (screen === "characters") {
      setScreen("landing");
    }
  }

  /*
   * THE TITLE SHOWN IN THE HEADER
   * ----------------------------
   * A short title for each screen, so you always know where you are.
   * On the category view it names the category, for example "Weapons".
   */
  function titleFor(screenName) {
    if (screenName === "characters") return "Whose inventory?";
    if (screenName === "categories") return "Inventory";
    if (screenName === "category") return CATEGORY_LABELS[selectedCategory] || "Inventory";
    if (screenName === "equipment") return "Equipment";
    if (screenName === "crafting") return "Crafting";
    return "GMporium";
  }

  /*
   * THE LOGIN SCREEN
   * ----------------
   * Shown when nobody is logged in yet. This is the only screen that
   * has a form. Everything below it (the logged-in screens) shares
   * one header with a back button and a log-out button.
   */
  if (!user) {
    return (
      <IonApp>
        <IonPage>
          <IonContent className="ion-padding">
            <div className="login">
              <h1>GMporium</h1>
              <p className="muted">Inventory manager for the table. Log in to begin.</p>
              <form onSubmit={login}>
                <IonList>
                  {/*
                    USERNAME FIELD
                    --------------
                    Where you type your login name (dm, uri, etsuko,
                    jelly, or odessa). Every keystroke updates form.username.
                  */}
                  <IonItem>
                    <IonInput
                      label="Username"
                      labelPlacement="stacked"
                      placeholder="dm, uri, etsuko, jelly, odessa"
                      value={form.username}
                      onIonInput={(e) =>
                        setForm({ ...form, username: e.detail.value ?? "" })
                      }
                    />
                  </IonItem>
                  {/*
                    PASSWORD FIELD
                    --------------
                    Where you type your password. The type="password"
                    hides what you type behind dots. Every keystroke
                    updates form.password.
                  */}
                  <IonItem>
                    <IonInput
                      label="Password"
                      labelPlacement="stacked"
                      type="password"
                      value={form.password}
                      onIonInput={(e) =>
                        setForm({ ...form, password: e.detail.value ?? "" })
                      }
                    />
                  </IonItem>
                  {/*
                    SERVER URL FIELD (PHONE ONLY)
                    -----------------------------
                    Only shown on the phone app, never on the web. The
                    phone needs your PC's address on the same Wi-Fi
                    (for example http://192.168.1.42:8080) because the
                    Vite proxy that handles this on the web does not
                    exist on the phone. It is saved when you log in,
                    so you only type it once.
                  */}
                  {isNative && (
                    <IonItem>
                      <IonInput
                        label="Server URL"
                        labelPlacement="stacked"
                        placeholder="http://192.168.1.42:8080"
                        value={serverUrl}
                        onIonInput={(e) => setServerUrl(e.detail.value ?? "")}
                      />
                    </IonItem>
                  )}
                </IonList>
                {isNative && (
                  <p className="muted small">
                    Your PC's address on the same Wi-Fi as the phone. Find it
                    with ipconfig (look for IPv4 Address). Leave it saved
                    once and the app remembers it.
                  </p>
                )}
                <IonButton expand="block" type="submit">
                  Log in
                </IonButton>
              </form>
              {error && (
                <IonText color="danger">
                  <p>{error}</p>
                </IonText>
              )}
              <p className="muted small">Dev logins: dm / dm, or a player name / password</p>
            </div>
          </IonContent>
        </IonPage>
      </IonApp>
    );
  }

  /*
   * DERIVED VALUES (WORKED OUT FROM STATE, NOT STORED SEPARATELY)
   * ------------------------------------------------------------
   * - selected: the character object whose id matches selectedId, or
   *   nothing when no character is picked yet. Every screen below
   *   reads the inventory from this one object.
   * - totalItems: how many items all the visible characters own put
   *   together. Shown on the landing screen's Inventory card, so the
   *   DM sees the whole party's count and a player sees only their own.
   */
  const selected = characters.find((c) => c.id === selectedId);
  const totalItems = characters.reduce((n, c) => n + c.items.length, 0);

  return (
    <IonApp>
      <IonPage>
        <IonHeader>
          <IonToolbar>
            {screen !== "landing" && (
              <IonButtons slot="start">
                <IonButton onClick={goBack}>Back</IonButton>
              </IonButtons>
            )}
            <IonTitle>{titleFor(screen)}</IonTitle>
            <IonButtons slot="end">
              <IonButton onClick={logout}>Log out ({user})</IonButton>
            </IonButtons>
          </IonToolbar>
        </IonHeader>
        <IonContent>
          <div className="app">
            {/*
              THE LANDING SCREEN
              ------------------
              The first screen after login. It has two options, Inventory
              and Equipment, each as a big tappable card. The Inventory
              card shows how many items you can see in total, so the
              DM sees the whole party's count and a player sees only
              their own. If no character is assigned to this login yet,
              the card is replaced by a message explaining that, because
              there is no inventory to open.
            */}
            {screen === "landing" && (
              <div>
                <h2>Welcome back, {user}.</h2>
                {characters.length === 0 ? (
                  <p className="muted">
                    No character assigned yet. Ask the DM to assign you a character.
                  </p>
                ) : (
                  <>
                    <IonCard className="landingcard" onClick={openInventory}>
                      <IonCardHeader>
                        <IonCardTitle>Inventory</IonCardTitle>
                        <IonCardSubtitle>
                          {totalItems} {totalItems === 1 ? "item" : "items"} · Weapons, armor, potions, gear, tools, treasure
                        </IonCardSubtitle>
                      </IonCardHeader>
                    </IonCard>
                    <IonCard className="landingcard" onClick={openEquipment}>
                      <IonCardHeader>
                        <IonCardTitle>Equipment</IonCardTitle>
                        <IonCardSubtitle>
                          Paper doll · what is worn and held, slot by slot
                        </IonCardSubtitle>
                      </IonCardHeader>
                    </IonCard>
                    <IonCard className="landingcard" onClick={openCrafting}>
                      <IonCardHeader>
                        <IonCardTitle>Crafting</IonCardTitle>
                        <IonCardSubtitle>
                          Recipe book · brew and build from what you carry
                        </IonCardSubtitle>
                      </IonCardHeader>
                    </IonCard>
                  </>
                )}
                <p className="muted small">
                  Character sheets, hit points, and resources are paused for now. This app is inventory only.
                </p>
              </div>
            )}

            {/*
              THE CHARACTER PICKER (DM ONLY)
              ------------------------------
              Only the DM ever sees this screen, because only the DM has
              more than one character. A player with one character skips
              straight from the landing screen to the category grid.
              Each card is one character; tapping it opens that
              character's inventory or equipment (whichever option
              you tapped on the landing screen), with a count of
              their items.
            */}
            {screen === "characters" && (
              <div>
                {characters.map((c) => (
                  <IonCard
                    key={c.id}
                    className="landingcard"
                    onClick={() => {
                      setSelectedId(c.id);
                      setScreen(
                        pickerTarget === "equipment"
                          ? "equipment"
                          : pickerTarget === "crafting"
                            ? "crafting"
                            : "categories"
                      );
                    }}
                  >
                    <IonCardHeader>
                      <IonCardTitle>{c.name}</IonCardTitle>
                      <IonCardSubtitle>
                        {c.items.length} {c.items.length === 1 ? "item" : "items"}
                      </IonCardSubtitle>
                    </IonCardHeader>
                  </IonCard>
                ))}
              </div>
            )}

            {/*
              THE CATEGORY GRID
              -----------------
              Seven tiles, one per item category. Tapping a tile opens
              the CategoryView screen for that category. The grid itself
              is in CategoryGrid.jsx; this block only hands it the
              selected character, tells it what to do when a tile
              is tapped (remember the category, show the category screen),
              and gives it handleChange() so the "Add item" button on
              the grid can swap in the updated character after an add.
            */}
            {screen === "categories" && selected && (
              <CategoryGrid
                character={selected}
                onSelect={(cat) => {
                  setSelectedCategory(cat);
                  setScreen("category");
                }}
                onChange={handleChange}
              />
            )}

            {/*
              THE CATEGORY VIEW
              -----------------
              The items in the one selected category, with search, sort,
              detail, equip / use / drop. Adding items is not done
              here: the "Add item" button lives on the category grid.
              The view itself is in CategoryView.jsx; this block only
              hands it the selected character and category, plus
              handleChange() so it can swap in the updated character
              after a change.
            */}
            {screen === "category" && selected && selectedCategory && (
              <CategoryView
                character={selected}
                category={selectedCategory}
                onChange={handleChange}
              />
            )}

            {/*
              THE EQUIPMENT SCREEN (PAPER DOLL)
              ---------------------------------
              The Diablo-style doll: one box per slot, with the equipped
              item written inside it. Tap an equipped item to unequip
              it, tap an empty slot to pick something that fits. The
              doll itself is in EquipmentPanel.jsx; this block only
              hands it the selected character, plus handleChange() so
              it can swap in the updated character after a change.
            */}
            {screen === "equipment" && selected && (
              <EquipmentPanel character={selected} onChange={handleChange} />
            )}

            {/*
              THE CRAFTING SCREEN (RECIPE BOOK)
              ---------------------------------
              The recipes this character may see, grouped by tool, with
              a quantity stepper and a Craft button on each card. The
              book itself is in CraftingPanel.jsx; this block only hands
              it the selected character, whether the login is the DM
              (the DM sees the whole party, so more than one character
              means DM: the "Add recipe" form is DM only), and
              handleChange() so it can swap in the updated character
              after a craft or a gold change.
            */}
            {screen === "crafting" && selected && (
              <CraftingPanel
                character={selected}
                isDm={characters.length > 1}
                onChange={handleChange}
              />
            )}
          </div>
        </IonContent>
      </IonPage>
    </IonApp>
  );
}
