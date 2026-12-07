import { useEffect, useState } from "react";
import {
  IonButton,
  IonButtons,
  IonCard,
  IonCardHeader,
  IonCardSubtitle,
  IonCardTitle,
  IonCol,
  IonContent,
  IonGrid,
  IonHeader,
  IonIcon,
  IonInput,
  IonItem,
  IonLabel,
  IonList,
  IonModal,
  IonProgressBar,
  IonRow,
  IonSearchbar,
  IonSegment,
  IonSegmentButton,
  IonSelect,
  IonSelectOption,
  IonText,
  IonTextarea,
  IonTitle,
  IonToolbar,
} from "@ionic/react";
// The "+" icon for the Add item tile, and the chevrons for the
// Charges card's collapse toggle, from the ionicons icon set.
import { add, chevronDown, chevronUp } from "ionicons/icons";
import { api } from "./api";
import {
  CATEGORIES,
  CATEGORY_ICONS,
  CATEGORY_LABELS,
  RARITIES,
  SUBCATEGORIES_BY_CATEGORY,
  SUBCATEGORY_LABELS,
  hasCharges,
} from "./inventory";

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the category grid: the screen you see after tapping
 * "Inventory" on the landing screen. It shows one big tile for each
 * of the seven item categories (Weapons, Armor, Consumables, Gear,
 * Tools, Treasure, Misc), and every item in the character's inventory
 * is sorted onto exactly one of those tiles.
 *
 * Each tile shows:
 *   - an icon for the category (from CATEGORY_ICONS in inventory.js),
 *   - the category name,
 *   - how many items are in that category,
 *   - how much those items weigh in total.
 * A tile with zero items is still shown (and still tappable), so you
 * can open it and add the first item in that category.
 *
 * Tapping a tile calls onSelect(category). App.jsx listens for that
 * and opens the CategoryView screen for that one category.
 *
 * ADDING ITEMS LIVES HERE, NOT IN THE CATEGORIES
 * ----------------------------------------------
 * The "Add item" button is on this screen, the whole inventory, not
 * inside one category. That is deliberate: adding from here searches
 * the whole catalog at once, and each result shows a chip with the
 * category it will land in, so you can tell a weapon from a potion
 * before you add it. Once added, the item goes to its own category:
 * a catalog item keeps the category it has in the catalog, and a
 * homebrew item goes to the category picked in its form. The tiles
 * above update their counts as soon as the backend answers, so you
 * can see where the item landed. The add sheet itself is the modal
 * at the bottom of this file, with the same two tabs as before:
 * search the shared catalog, or add a homebrew item of your own.
 */

export default function CategoryGrid({ character, onSelect, onChange }) {
  // showAdd: the Add Item sheet is open. addTab: which half of it is
  // showing, "search" (the item catalog) or "homebrew" (your own item).
  const [showAdd, setShowAdd] = useState(false);
  const [addTab, setAddTab] = useState("search");
  // The catalog search: what was typed, what came back, and how many
  // of a picked item to add. The search runs on a short delay (see the
  // effect below), so typing does not fire a request per keystroke.
  // There is no category here: the search covers the whole catalog,
  // and each result carries its own category chip.
  const [catalogQuery, setCatalogQuery] = useState("");
  const [catalogResults, setCatalogResults] = useState([]);
  const [catalogQty, setCatalogQty] = useState(1);
  const [error, setError] = useState("");
  // Whether the Charges card at the top of the screen is open or
  // collapsed. It starts collapsed, so the inventory screen stays
  // clean and the counts are one tap away on the chevron in the
  // card's header. With a long list, it stays out of the way until
  // it is needed.
  const [chargesOpen, setChargesOpen] = useState(false);
  // The homebrew form. The category starts as MISC, the catch-all:
  // with no category screen to inherit from, the picker below is
  // where the category is chosen, and MISC is the honest default
  // until you pick one. Tags are typed as one line, separated by
  // commas ("healing, magical"), and split into a list on submit.
  const [form, setForm] = useState({
    name: "",
    quantity: 1,
    category: "MISC",
    subcategory: "NONE",
    weight: 0,
    rarity: "COMMON",
    description: "",
    effectText: "",
    price: "",
    maxCharges: "",
    currentCharges: "",
    tags: "",
    notes: "",
  });

  /*
   * MUTATE: RUN A BACKEND CHANGE, THEN UPDATE THE SCREEN
   * ---------------------------------------------------
   * Every change (here: adding an item) goes through this helper.
   * It calls the backend function it was given, waits for the updated
   * character to come back, and hands it to onChange() in App.jsx,
   * which swaps the new character into the list. That is how the
   * tiles above update their counts without re-fetching everything.
   * If the backend says no (for example, a 403 because the item is
   * not yours), the error message is shown at the top instead of
   * crashing.
   */
  async function mutate(fn) {
    setError("");
    try {
      onChange(await fn());
      return true;
    } catch (e) {
      setError(e.message);
      return false;
    }
  }

  // Search the whole catalog as you type, on a short delay so typing
  // does not fire a request per keystroke. An empty search browses
  // the catalog: the first 20 entries, alphabetical, across every
  // category. No category is passed, so the backend searches them all.
  useEffect(() => {
    if (!showAdd || addTab !== "search") return;
    const timer = setTimeout(async () => {
      try {
        setCatalogResults(await api.searchCatalog(catalogQuery));
      } catch (e) {
        setError(e.message);
      }
    }, 250);
    return () => clearTimeout(timer);
  }, [showAdd, addTab, catalogQuery]);

  /*
   * ADD ITEM: THE HOMEBREW FORM SUBMIT
   * ----------------------------------
   * Runs when the "Add" button in the homebrew form is pressed. It
   * sends the form to the backend, then resets the form (ready for
   * the next item) and closes the sheet. The new item lands in the
   * category picked in the form, because that is what is sent.
   */
  async function addItem(e) {
    e.preventDefault();
    await mutate(() =>
      api.addItem(character.id, {
        ...form,
        quantity: Number(form.quantity),
        weight: Number(form.weight),
        // An empty price box sends null ("price unknown"), not 0:
        // 0 would mean the item is free. The tags line is split on
        // commas into a list, with empty pieces dropped. Charges work
        // the same way: an empty max sends null ("no charges"), and an
        // empty "charges left" sends null too, which the backend reads
        // as "start full".
        price: form.price === "" ? null : Number(form.price),
        maxCharges: form.maxCharges === "" ? null : Number(form.maxCharges),
        currentCharges: form.currentCharges === "" ? null : Number(form.currentCharges),
        tags: form.tags.split(",").map((s) => s.trim()).filter((s) => s !== ""),
      })
    );
    setForm({ name: "", quantity: 1, category: "MISC", subcategory: "NONE", weight: 0, rarity: "COMMON", description: "", effectText: "", price: "", maxCharges: "", currentCharges: "", tags: "", notes: "" });
    setShowAdd(false);
  }

  /*
   * COUNTING ITEMS PER CATEGORY
   * ---------------------------
   * Go through every item the character owns and count them by
   * category. Equipped items count too: a sword you are holding is
   * still a weapon, and it still belongs on the Weapons tile.
   * The result is a small lookup table like { WEAPON: 2, GEAR: 1 }.
   * Categories with no items simply do not appear in the table yet,
   * so the tile code below treats a missing entry as 0.
   */
  const counts = {};
  const weights = {};
  character.items.forEach((item) => {
    counts[item.category] = (counts[item.category] || 0) + 1;
    weights[item.category] =
      (weights[item.category] || 0) + item.weight * item.quantity;
  });

  /*
   * THE WEIGHT BAR (TOP OF THE SCREEN)
   * ---------------------------------
   * The character's total carried weight against their carrying
   * capacity (strength x 15 lb, worked out by the backend and sent
   * with the character). The bar fills up as the backpack gets
   * heavier, and turns red when the character is carrying too much.
   * This is the only place the capacity rule is shown now that the
   * character sheet is gone.
   */
  const capacity = character.carryingCapacity ?? 0;
  const totalWeight = character.totalWeight ?? 0;
  const weightPct = capacity > 0 ? Math.min(100, (totalWeight / capacity) * 100) : 0;
  const overCapacity = capacity > 0 && totalWeight > capacity;

  // The items with charges (a wand, a staff), for the summary at the
  // top of the screen. hasCharges() is true when the item has a max
  // charge count; most items have none, so this list is usually short.
  const chargedItems = (character.items ?? []).filter(hasCharges);

  return (
    <div>
      {/*
        THE CHARGES SUMMARY
        -------------------
        One place for every item with charges, at the top of the
        inventory screen, above the category tiles. Each row shows the
        item's name and how many charges are left ("3 / 7"), and the
        row turns red at zero, so a spent wand is easy to spot. This
        card is for TRACKING only: there is no Use button here, so a
        charge can never be spent by accident from this screen.
        Spending one happens on the item's own detail sheet instead.
        The chevron in the header expands the card (header stays
        visible), and it starts collapsed, so the inventory screen
        stays clean until the counts are needed. The Refill all button
        at the bottom refills every charged item to full at once,
        the morning-after-a-long-rest action. The whole card only
        appears when the character owns at least one item with
        charges: with none, there is nothing to track, and the screen
        stays clean.
      */}
      {chargedItems.length > 0 && (
        <IonCard className="chargecard">
          <IonCardHeader>
            <div className="chargerow">
              <IonCardTitle>Charges</IonCardTitle>
              <IonButton
                fill="clear"
                size="small"
                onClick={() => setChargesOpen(!chargesOpen)}
              >
                <IonIcon icon={chargesOpen ? chevronUp : chevronDown} />
              </IonButton>
            </div>
          </IonCardHeader>
          {chargesOpen && (
            <>
              <IonList>
                {chargedItems.map((item) => (
                  <IonItem key={item.id}>
                    <IonLabel>
                      {item.name}
                      <p>
                        <IonText color={item.currentCharges > 0 ? undefined : "danger"}>
                          {item.currentCharges ?? 0} / {item.maxCharges} charges left
                        </IonText>
                      </p>
                    </IonLabel>
                  </IonItem>
                ))}
              </IonList>
              <div className="chargerow" style={{ padding: "0 1rem 1rem" }}>
                <IonButton
                  fill="outline"
                  size="small"
                  onClick={() => mutate(() => api.refillAllCharges(character.id))}
                >
                  Refill all
                </IonButton>
              </div>
            </>
          )}
        </IonCard>
      )}
      {/*
        THE GRID OF CATEGORY TILES
        --------------------------
        One tile per category, two tiles across on a phone (size="6"
        means 6 of 12 columns, so two fit per row). Each tile is an
        IonCard, and tapping it opens that category. The whole card is
        the button: there is no separate "open" button to hunt for.
      */}
      <IonGrid>
        <IonRow>
          {CATEGORIES.map((cat) => (
            <IonCol key={cat} size="6">
              <IonCard className="catcard" onClick={() => onSelect(cat)}>
                <IonCardHeader>
                  {/*
                    THE TILE ICON
                    -------------
                    The picture for this category, looked up by category
                    name in CATEGORY_ICONS (inventory.js). It sits above
                    the name, centered, and its size and color come from
                    the .catcard rules in index.css. Change the icon by
                    changing the map in inventory.js, not this line.
                  */}
                  <IonIcon icon={CATEGORY_ICONS[cat]} className="caticon" />
                  <IonCardTitle>{CATEGORY_LABELS[cat]}</IonCardTitle>
                  <IonCardSubtitle>
                    {counts[cat] || 0} {(counts[cat] || 0) === 1 ? "item" : "items"}
                    {" · "}
                    {weights[cat] || 0} lb
                  </IonCardSubtitle>
                </IonCardHeader>
              </IonCard>
            </IonCol>
          ))}

          {/*
            THE ADD ITEM TILE (LAST TILE IN THE GRID)
            ----------------------------------------
            The twelfth tile, so the grid fills out evenly: 11
            categories plus this one makes 6 rows of 2, with no
            lone tile hanging at the bottom. It looks like the
            other tiles on purpose (same card, same icon-above-name
            layout) but its "+" icon and "Add item" name mark it as
            an action, not a category. Tapping it opens the same
            Add Item sheet the old button opened: search the catalog
            or add a homebrew item, and it lands in its own category.
            The subtitle line is there so this card is exactly the
            same height as the category tiles.
          */}
          <IonCol size="6">
            <IonCard
              className="catcard"
              onClick={() => {
                setAddTab("search");
                setCatalogQuery("");
                setCatalogQty(1);
                setShowAdd(true);
              }}
            >
              <IonCardHeader>
                <IonIcon icon={add} className="caticon" />
                <IonCardTitle>Add item</IonCardTitle>
                <IonCardSubtitle>Catalog or homebrew</IonCardSubtitle>
              </IonCardHeader>
            </IonCard>
          </IonCol>
        </IonRow>
      </IonGrid>

      {/*
        THE WEIGHT BAR
        --------------
        Shown under the grid. "totalWeight / capacity lb" is the plain
        text version of the same numbers, for when the bar alone is not
        clear enough.
      */}
      <IonProgressBar
        value={weightPct / 100}
        color={overCapacity ? "danger" : "primary"}
      />
      <IonText color={overCapacity ? "danger" : "medium"}>
        <p>
          {totalWeight} / {capacity} lb
          {overCapacity && " — encumbered!"}
        </p>
      </IonText>

      {error && <p className="error">{error}</p>}

      {/*
        THE ADD-ITEM SHEET (MODAL)
        --------------------------
        Opens when you tap "Add item". Two tabs, picked with the
        segmented control at the top:
        - "Search items": search the shared catalog of standard items
          across ALL categories. Typing narrows the list; an empty
          search browses the first 20 entries, alphabetical. Each
          result shows only its name plus a chip with the category it
          will land in (Weapons, Potions, and so on), so you know
          where it is going before you add it. Tapping Add copies
          that item into this character's inventory, keeping the
          category it has in the catalog, with its description,
          price, and tags already filled in.
        - "Homebrew": your own item, typed in by hand. The category
          starts as Misc, so pick the right one in the form: the item
          lands in the category you choose. Submitting calls
          addItem() above, which sends it to the backend and closes
          this sheet.
      */}
      <IonModal isOpen={showAdd} onDidDismiss={() => setShowAdd(false)}>
        <IonHeader>
          <IonToolbar>
            <IonTitle>Add item</IonTitle>
            <IonButtons slot="end">
              <IonButton onClick={() => setShowAdd(false)}>Cancel</IonButton>
            </IonButtons>
          </IonToolbar>
        </IonHeader>
        <IonContent className="ion-padding">
          <IonSegment
            value={addTab}
            onIonChange={(e) => setAddTab(e.detail.value)}
          >
            <IonSegmentButton value="search">
              <IonLabel>Search items</IonLabel>
            </IonSegmentButton>
            <IonSegmentButton value="homebrew">
              <IonLabel>Homebrew</IonLabel>
            </IonSegmentButton>
          </IonSegment>

          {addTab === "search" && (
            <>
              {/*
                CATALOG SEARCH
                --------------
                The search bar filters the whole catalog by name as
                you type (with a short delay, so it does not search on
                every keystroke). The quantity box says how many of
                the item to add when you tap its Add button. Each
                result shows only the name and a chip with its
                category, on purpose: the price, description, and tags
                are not needed to pick the right item, and they still
                show on the item's detail sheet once it is in your
                inventory.
              */}
              <IonSearchbar
                value={catalogQuery}
                debounce={150}
                showClearButton="focus"
                placeholder="Search all items..."
                onIonInput={(e) => setCatalogQuery(e.detail.value ?? "")}
              />
              <IonItem>
                <IonInput
                  label="How many"
                  labelPlacement="stacked"
                  type="number"
                  min="1"
                  value={catalogQty}
                  onIonInput={(e) => setCatalogQty(e.detail.value ?? 1)}
                />
              </IonItem>
              {catalogResults.length === 0 && (
                <IonText color="medium">
                  <p>
                    {catalogQuery
                      ? "No items match that search."
                      : "Nothing in the catalog yet."}
                  </p>
                </IonText>
              )}
              <IonList>
                {catalogResults.map((entry) => (
                  <IonItem key={entry.id}>
                    <IonLabel>
                      <h2>
                        {entry.name}
                      </h2>
                      {/*
                        THE CATEGORY CHIP
                        -----------------
                        One chip saying which category this item will
                        land in when added (Weapons, Potions, and so
                        on). It reuses the tag chip style, so it reads
                        the same way tags do. The category comes from
                        the catalog entry itself, and adding keeps it:
                        the backend copies the catalog category, so
                        this chip is a promise of where the item goes.
                      */}
                      <div className="tagrow">
                        <span className="tagchip">
                          {CATEGORY_LABELS[entry.category] || entry.category}
                        </span>
                      </div>
                    </IonLabel>
                    <IonButton
                      slot="end"
                      onClick={async () => {
                        const ok = await mutate(() =>
                          api.addFromCatalog(character.id, entry.id, Number(catalogQty) || 1)
                        );
                        if (ok) setShowAdd(false);
                      }}
                    >
                      Add
                    </IonButton>
                  </IonItem>
                ))}
              </IonList>
            </>
          )}

          {addTab === "homebrew" && (
          <>
          {/*
            THE FORM FIELDS, IN ORDER
            -------------------------
            Name (required), quantity, category, subcategory, weight
            per unit, rarity, description, price in gold, tags
            (comma-separated), and notes (optional). The category and
            subcategory together decide which slot the item can go into
            later, so they are the two fields to get right: a helmet is
            GEAR + HEAD, a shield is GEAR + SHIELD. Changing the
            category resets the subcategory to the first sensible one
            for the new category, so the two can never disagree.
          */}
          <form onSubmit={addItem}>
            <IonList>
              <IonItem>
                <IonInput
                  label="Item name"
                  labelPlacement="stacked"
                  required
                  value={form.name}
                  onIonInput={(e) => setForm({ ...form, name: e.detail.value ?? "" })}
                />
              </IonItem>
              <IonItem>
                <IonInput
                  label="Quantity"
                  labelPlacement="stacked"
                  type="number"
                  min="1"
                  value={form.quantity}
                  onIonInput={(e) =>
                    setForm({ ...form, quantity: e.detail.value ?? 1 })
                  }
                />
              </IonItem>
              <IonItem>
                <IonSelect
                  label="Category"
                  labelPlacement="stacked"
                  value={form.category}
                  onIonChange={(e) => {
                    const nextCat = e.detail.value;
                    setForm({
                      ...form,
                      category: nextCat,
                      subcategory: (SUBCATEGORIES_BY_CATEGORY[nextCat] || ["NONE"])[0],
                    });
                  }}
                  interface="action-sheet"
                >
                  {CATEGORIES.map((c) => (
                    <IonSelectOption key={c} value={c}>
                      {CATEGORY_LABELS[c]}
                    </IonSelectOption>
                  ))}
                </IonSelect>
              </IonItem>
              {/*
                SUBCATEGORY PICKER
                ------------------
                The finer kind inside the chosen category. This is what
                decides which paper-doll slot the item can go into: a
                helmet is GEAR with subcategory HEAD, a shield is GEAR
                with subcategory SHIELD. The options change with the
                category above, so you are never offered HEAD for a
                potion. Changing the category resets this to the first
                sensible subcategory for the new category.
              */}
              <IonItem>
                <IonSelect
                  label="Subcategory"
                  labelPlacement="stacked"
                  value={form.subcategory}
                  onIonChange={(e) => setForm({ ...form, subcategory: e.detail.value })}
                  interface="action-sheet"
                >
                  {(SUBCATEGORIES_BY_CATEGORY[form.category] || ["NONE"]).map((s) => (
                    <IonSelectOption key={s} value={s}>
                      {SUBCATEGORY_LABELS[s]}
                    </IonSelectOption>
                  ))}
                </IonSelect>
              </IonItem>
              <IonItem>
                <IonInput
                  label="Weight (lb each)"
                  labelPlacement="stacked"
                  type="number"
                  min="0"
                  step="0.1"
                  value={form.weight}
                  onIonInput={(e) =>
                    setForm({ ...form, weight: e.detail.value ?? 0 })
                  }
                />
              </IonItem>
              <IonItem>
                <IonSelect
                  label="Rarity"
                  labelPlacement="stacked"
                  value={form.rarity}
                  onIonChange={(e) => setForm({ ...form, rarity: e.detail.value })}
                  interface="action-sheet"
                >
                  {RARITIES.map((r) => (
                    <IonSelectOption key={r} value={r}>
                      {r.charAt(0) + r.slice(1).toLowerCase().replace("_", " ")}
                    </IonSelectOption>
                  ))}
                </IonSelect>
              </IonItem>
              {/*
                DESCRIPTION, EFFECTS, PRICE, AND TAGS
                -------------------------------------
                The detail-sheet fields, filled in here when the item is
                created:
                - Flavor text: a few words about what the item is and
                  what it looks like, shown in full when you tap the
                  item. This used to be called just "Description".
                - Effects: what the item DOES in the game, in plain
                  words ("Restores 2d4+2 hit points when drunk").
                  Shown under its own "Effects" heading on the detail
                  sheet, separate from the flavor text, so neither
                  one turns into a wall of text.
                - Price: what it costs in gold pieces. Leave it blank
                  when the price is unknown: blank means "unknown", not
                  "free".
                - Tags: short labels, typed as one line separated by
                  commas ("healing, magical"). The submit handler above
                  splits this line into a list before sending it.
                The submit sends the whole form as it is, so the new
                effectText field travels to the backend with the rest.
              */}
              <IonItem>
                <IonTextarea
                  label="Flavor text (optional)"
                  labelPlacement="stacked"
                  placeholder="What the item is. **bold** and *italic* work, blank lines make new paragraphs"
                  rows={3}
                  value={form.description}
                  onIonInput={(e) => setForm({ ...form, description: e.detail.value ?? "" })}
                />
              </IonItem>
              <IonItem>
                <IonTextarea
                  label="Effects (optional)"
                  labelPlacement="stacked"
                  placeholder="What the item does in the game. **bold** and *italic* work, blank lines make new paragraphs"
                  rows={3}
                  value={form.effectText}
                  onIonInput={(e) => setForm({ ...form, effectText: e.detail.value ?? "" })}
                />
              </IonItem>
              <IonItem>
                <IonInput
                  label="Price (gold, optional)"
                  labelPlacement="stacked"
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.price}
                  onIonInput={(e) => setForm({ ...form, price: e.detail.value ?? "" })}
                />
              </IonItem>
              <IonItem>
                <IonInput
                  label="Max charges (optional)"
                  labelPlacement="stacked"
                  placeholder="7, for a wand"
                  type="number"
                  min="0"
                  step="1"
                  value={form.maxCharges}
                  onIonInput={(e) => setForm({ ...form, maxCharges: e.detail.value ?? "" })}
                />
              </IonItem>
              <IonItem>
                <IonInput
                  label="Charges left (optional, blank = full)"
                  labelPlacement="stacked"
                  placeholder="Leave blank for a fresh item"
                  type="number"
                  min="0"
                  step="1"
                  value={form.currentCharges}
                  onIonInput={(e) => setForm({ ...form, currentCharges: e.detail.value ?? "" })}
                />
              </IonItem>
              <IonItem>
                <IonInput
                  label="Tags (optional, comma-separated)"
                  labelPlacement="stacked"
                  placeholder="healing, magical"
                  value={form.tags}
                  onIonInput={(e) => setForm({ ...form, tags: e.detail.value ?? "" })}
                />
              </IonItem>
              <IonItem>
                <IonInput
                  label="Notes (optional)"
                  labelPlacement="stacked"
                  value={form.notes}
                  onIonInput={(e) => setForm({ ...form, notes: e.detail.value ?? "" })}
                />
              </IonItem>
            </IonList>
            {/*
              THE ADD BUTTON
              --------------
              Submits the form, which runs addItem() above: the item is
              sent to the backend, the form resets, and this modal
              closes. The new item appears on its category's tile, and
              opening that tile shows it in the grid.
            */}
            <IonButton expand="block" type="submit" style={{ marginTop: "1rem" }}>
              Add
            </IonButton>
          </form>
          </>
          )}
        </IonContent>
      </IonModal>
    </div>
  );
}
