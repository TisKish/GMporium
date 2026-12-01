import { useState } from "react";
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
  IonInput,
  IonItem,
  IonLabel,
  IonList,
  IonModal,
  IonRow,
  IonSearchbar,
  IonSelect,
  IonSelectOption,
  IonText,
  IonTitle,
  IonToolbar,
} from "@ionic/react";
import { api } from "./api";
import {
  CATEGORIES,
  CATEGORY_LABELS,
  RARITIES,
  SLOT_LABELS,
  SUBCATEGORIES_BY_CATEGORY,
  SUBCATEGORY_LABELS,
  slotsFor,
} from "./inventory";

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is one category opened up: for example, tapping "Weapons" on
 * the category grid opens this screen showing only the weapons.
 * Everything on this screen is about managing those items:
 *   - see them as cards in a grid (name, quantity, weight),
 *   - search them by name and sort them by name, weight, or quantity,
 *   - tap one to open its detail sheet, where you can equip it,
 *     unequip it, use it (if it is a consumable), or drop it,
 *   - add a brand-new item to this category with the "Add item" button.
 *
 * This screen only ever shows ONE category. The category comes in as a
 * prop from App.jsx, which set it when you tapped the tile. The add-item
 * form starts with this category already picked, so a weapon you add
 * here lands in Weapons without you having to choose again.
 *
 * Unlike the old inventory tab, equipped items are shown here too.
 * An equipped sword is still a weapon, and you need to see it to
 * unequip it. Equipped items are marked "Equipped" on their card.
 */

export default function CategoryView({ character, category, onChange }) {
  const [search, setSearch] = useState("");
  const [sort, setSort] = useState("name");
  const [selectedId, setSelectedId] = useState(null);
  const [equipSlot, setEquipSlot] = useState("MAIN_HAND");
  const [showForm, setShowForm] = useState(false);
  const [error, setError] = useState("");
  const [form, setForm] = useState({
    name: "",
    quantity: 1,
    category: category,
    subcategory: (SUBCATEGORIES_BY_CATEGORY[category] || ["NONE"])[0],
    weight: 0,
    rarity: "COMMON",
    notes: "",
  });

  /*
   * MUTATE: RUN A BACKEND CHANGE, THEN UPDATE THE SCREEN
   * ---------------------------------------------------
   * Every change (equip, use, drop, add) goes through this helper.
   * It calls the backend function it was given, waits for the updated
   * character to come back, and hands it to onChange() in App.jsx,
   * which swaps the new character into the list. That is how the
   * screen updates without re-fetching everything. If the backend
   * says no (for example, a 403 because the item is not yours), the
   * error message is shown at the top instead of crashing.
   */
  async function mutate(fn) {
    setError("");
    try {
      onChange(await fn());
      setSearch("");
    } catch (e) {
      setError(e.message);
    }
  }

  /*
   * THE ITEMS TO SHOW
   * -----------------
   * Start with only this category's items, then narrow them by the
   * search box, then sort them. The sort is a plain comparison:
   * by name (alphabetical), by total weight (heaviest first), or by
   * quantity (biggest stack first).
   */
  const visible = character.items
    .filter((i) => i.category === category)
    .filter((i) => i.name.toLowerCase().includes(search.toLowerCase()))
    .sort((a, b) => {
      if (sort === "weight") return b.weight * b.quantity - a.weight * a.quantity;
      if (sort === "quantity") return b.quantity - a.quantity;
      return a.name.localeCompare(b.name);
    });

  const selected = character.items.find((i) => i.id === selectedId) || null;
  // The slots this item could go into, from its (category, subcategory)
  // pair. Empty when the item is never worn (a potion, a rope), so no
  // Equip button appears for it. slotsFor() mirrors the backend rules.
  const equippableSlots = selected ? slotsFor(selected) : [];
  const equippable = equippableSlots.length > 0;

  /*
   * ADD ITEM: THE FORM SUBMIT
   * -------------------------
   * Runs when the "Add" button in the form is pressed. It sends the
   * form to the backend, then resets the form (ready for the next item)
   * and closes the form. The new item appears in this category
   * because the form's category starts as this screen's category.
   */
  async function addItem(e) {
    e.preventDefault();
    await mutate(() =>
      api.addItem(character.id, {
        ...form,
        quantity: Number(form.quantity),
        weight: Number(form.weight),
      })
    );
    setForm({ name: "", quantity: 1, category, subcategory: (SUBCATEGORIES_BY_CATEGORY[category] || ["NONE"])[0], weight: 0, rarity: "COMMON", notes: "" });
    setShowForm(false);
  }

  return (
    <div>
      {error && <p className="error">{error}</p>}

      {/*
        SEARCH AND SORT
        --------------
        The search bar filters by name as you type. The sort dropdown
        picks the order the cards appear in. Neither of these talks to
        the backend: they only rearrange the items already on screen.
      */}
      <IonSearchbar
        value={search}
        debounce={150}
        showClearButton="focus"
        placeholder={`Search ${CATEGORY_LABELS[category].toLowerCase()}...`}
        onIonInput={(e) => setSearch(e.detail.value ?? "")}
      />

      <IonItem>
        <IonSelect
          value={sort}
          onIonChange={(e) => setSort(e.detail.value)}
          label="Sort"
          interface="action-sheet"
        >
          <IonSelectOption value="name">Name</IonSelectOption>
          <IonSelectOption value="weight">Weight</IonSelectOption>
          <IonSelectOption value="quantity">Quantity</IonSelectOption>
        </IonSelect>
      </IonItem>

      {visible.length === 0 && (
        <IonText color="medium">
          <p>
            {character.items.filter((i) => i.category === category).length === 0
              ? `No ${CATEGORY_LABELS[category].toLowerCase()} yet. Add the first one below.`
              : "Nothing matches that search."}
          </p>
        </IonText>
      )}

      {/*
        THE ITEM CARDS
        --------------
        One card per item in this category, two across on a phone.
        Tapping a card opens its detail sheet (the modal below). If the
        item is equipped, its card says so, so you can tell at a glance
        which sword is in your hand and which is in your pack.
      */}
      <IonGrid>
        <IonRow>
          {visible.map((item) => (
            <IonCol key={item.id} size="6" sizeMd="4">
              <IonCard
                className={`invcard ${selectedId === item.id ? "selected" : ""}`}
                onClick={() => {
                  setSelectedId(item.id);
                  const slots = slotsFor(item);
                  if (slots.length > 0) setEquipSlot(slots[0]);
                }}
              >
                <IonCardHeader>
                  <IonCardTitle className={`rarity-${item.rarity.toLowerCase()}`}>
                    {item.name}
                    {item.quantity > 1 && ` ×${item.quantity}`}
                  </IonCardTitle>
                  <IonCardSubtitle>
                    {item.weight * item.quantity} lb
                    {item.equippedSlot && ` · Equipped (${SLOT_LABELS[item.equippedSlot]})`}
                  </IonCardSubtitle>
                </IonCardHeader>
              </IonCard>
            </IonCol>
          ))}
        </IonRow>
      </IonGrid>

      <IonButton expand="block" onClick={() => setShowForm(true)}>
        Add item
      </IonButton>

      {/*
        THE DETAIL SHEET (MODAL)
        ------------------------
        Opens when you tap an item card. It shows the item's rarity,
        weight, and notes, and the actions that make sense for it:
        Equip (only for weapons, armor, and treasure, with a slot
        picker), Unequip (only if it is currently equipped), Use
        (only for consumables, like a potion), and Drop (always, with
        a "are you sure?" check first). Closing the sheet just hides
        it; nothing is changed by closing.
      */}
      <IonModal isOpen={selected !== null} onDidDismiss={() => setSelectedId(null)}>
        <IonHeader>
          <IonToolbar>
            <IonTitle>{selected?.name}</IonTitle>
            <IonButtons slot="end">
              <IonButton onClick={() => setSelectedId(null)}>Close</IonButton>
            </IonButtons>
          </IonToolbar>
        </IonHeader>
        <IonContent className="ion-padding">
          {selected && (
            <>
              <IonText color="medium">
                <p>
                  {selected.rarity.charAt(0) + selected.rarity.slice(1).toLowerCase()} ·{" "}
                  {CATEGORY_LABELS[selected.category]} ·{" "}
                  {SUBCATEGORY_LABELS[selected.subcategory || "NONE"]} ·{" "}
                  {selected.weight} lb each ·{" "}
                  {selected.weight * selected.quantity} lb total
                  {selected.equippedSlot &&
                    ` · equipped (${SLOT_LABELS[selected.equippedSlot]})`}
                </p>
              </IonText>
              {selected.notes && <p>{selected.notes}</p>}
              {equippable && (
                <IonItem>
                  <IonSelect
                    value={equipSlot}
                    onIonChange={(e) => setEquipSlot(e.detail.value)}
                    label="Equip to"
                    interface="action-sheet"
                  >
                    {equippableSlots.map((s) => (
                      <IonSelectOption key={s} value={s}>
                        {SLOT_LABELS[s]}
                      </IonSelectOption>
                    ))}
                  </IonSelect>
                </IonItem>
              )}
              <div className="row" style={{ marginTop: "1rem" }}>
                {equippable && (
                  <IonButton
                    onClick={() => mutate(() => api.equipItem(selected.id, equipSlot))}
                  >
                    Equip
                  </IonButton>
                )}
                {selected.equippedSlot && (
                  <IonButton
                    onClick={() => mutate(() => api.unequipItem(selected.id))}
                  >
                    Unequip
                  </IonButton>
                )}
                {/*
                  THE USE BUTTON (POTIONS AND FOOD ONLY)
                  --------------------------------------
                  Only potions and food can be used from the detail sheet:
                  drinking a potion or eating a ration. Everything else
                  (weapons, scrolls, keys, tools) has no Use action, so
                  no button appears for it. This used to check for the
                  old CONSUMABLE category; with the new category list,
                  potions and food are the usable ones.
                */}
                {(selected.category === "POTION" || selected.category === "FOOD") && (
                  <IonButton onClick={() => mutate(() => api.useItem(selected.id))}>
                    Use
                  </IonButton>
                )}
                <IonButton
                  color="danger"
                  onClick={() =>
                    window.confirm(`Drop ${selected.name}?`) &&
                    mutate(() => api.dropItem(selected.id))
                  }
                >
                  Drop
                </IonButton>
              </div>
              {equippable && (
                <IonText color="medium">
                  <p className="small">
                    Equipping into an occupied slot swaps the old item back to
                    your backpack.
                  </p>
                </IonText>
              )}
            </>
          )}
        </IonContent>
      </IonModal>

      {/*
        THE ADD-ITEM FORM (MODAL)
        -------------------------
        Opens when you tap "Add item". The category starts as this
        screen's category, so you usually only fill in the name,
        quantity, and weight. Rarity defaults to Common and notes are
        optional. Submitting calls addItem() above, which sends it to
        the backend and closes this form.
      */}
      <IonModal isOpen={showForm} onDidDismiss={() => setShowForm(false)}>
        <IonHeader>
          <IonToolbar>
            <IonTitle>Add item</IonTitle>
            <IonButtons slot="end">
              <IonButton onClick={() => setShowForm(false)}>Cancel</IonButton>
            </IonButtons>
          </IonToolbar>
        </IonHeader>
        <IonContent className="ion-padding">
          {/*
            THE FORM FIELDS, IN ORDER
            -------------------------
            Name (required), quantity, category, subcategory, weight
            per unit, rarity, and notes (optional). The category and
            subcategory together decide which slot the item can go into
            later, so they are the two fields to get right: a helmet is
            GEAR + HEAD, a shield is GEAR + SHIELD in the new category list. Changing the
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
              closes. The new item appears in this category's grid.
            */}
            <IonButton expand="block" type="submit" style={{ marginTop: "1rem" }}>
              Add
            </IonButton>
          </form>
        </IonContent>
      </IonModal>
    </div>
  );
}
