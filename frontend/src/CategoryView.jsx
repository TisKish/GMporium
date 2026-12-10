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
  IonInput,
  IonItem,
  IonLabel,
  IonModal,
  IonRow,
  IonSearchbar,
  IonSegment,
  IonSegmentButton,
  IonSelect,
  IonSelectOption,
  IonText,
  IonTitle,
  IonToolbar,
} from "@ionic/react";
import { api } from "./api";
import {
  CATEGORY_LABELS,
  SLOT_LABELS,
  SUBCATEGORY_LABELS,
  equippedInSlot,
  formatPrice,
  formatText,
  hasAttunementTag,
  hasCharges,
  slotsFor,
  sortedTags,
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
 *     unequip it, use it (if it is a consumable), spend one of its
 *     charges or refill them (if it holds charges), adjust the
 *     quantity of the stack, or drop it.
 * Adding items does NOT live here: the "Add item" button is on the
 * category grid (the whole inventory), so adding searches the whole
 * catalog at once and each item lands in its own category.
 *
 * This screen only ever shows ONE category. The category comes in as a
 * prop from App.jsx, which set it when you tapped the tile.
 *
 * Unlike the old inventory tab, equipped items are shown here too.
 * An equipped sword is still a weapon, and you need to see it to
 * unequip it. Equipped items are marked "Equipped" on their card.
 */

export default function CategoryView({ character, category, onChange }) {
  const [search, setSearch] = useState("");
  const [sort, setSort] = useState("name");
  const [selectedId, setSelectedId] = useState(null);
  // Which tab of the detail sheet is showing: "flavor" (the
  // description) or "effects" (the in-game rules). It is reset to
  // flavor every time a different item is opened, so a new sheet never
  // opens on the tab the last item was left on.
  const [detailTab, setDetailTab] = useState("flavor");
  const [equipSlot, setEquipSlot] = useState("MAIN_HAND");
  // The text in the quantity box on the detail sheet, while it is
  // being typed. Null means "no typing in progress": the box shows
  // the item's real count. It resets to null whenever a different
  // item is opened, so one item's half-typed number never leaks into
  // the next sheet.
  const [qtyText, setQtyText] = useState(null);
  useEffect(() => {
    setQtyText(null);
  }, [selectedId]);
  // The last error message from the backend, shown at the top of the
  // screen. Empty when there is no error to show.
  const [error, setError] = useState("");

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
      return true;
    } catch (e) {
      setError(e.message);
      return false;
    }
  }

  /*
   * COMMITQTY: SEND A TYPED QUANTITY TO THE BACKEND
   * ----------------------------------------------
   * Runs when the quantity box on the detail sheet is left, or Enter
   * is pressed in it. A blank or unchanged value does nothing; a
   * negative or non-number is ignored and the box resets to the real
   * count. Zero removes the stack entirely, the same as using the
   * last potion: a stack of zero is not a stack.
   */
  async function commitQty() {
    if (!selected || qtyText === null || qtyText === "") {
      setQtyText(null);
      return;
    }
    const n = Math.floor(Number(qtyText));
    setQtyText(null);
    if (!Number.isFinite(n) || n < 0 || n === selected.quantity) return;
    await mutate(() => api.setQuantity(selected.id, n));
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
  // It takes the character too, so a blocked off hand (a two-handed
  // weapon in the main hand) never appears as an option.
  const equippableSlots = selected ? slotsFor(selected, character) : [];
  const equippable = equippableSlots.length > 0;
  // The item in the active set's off hand, if any. Only used for the
  // two-handed warning below: equipping a two-hander sends this item
  // back to the backpack.
  const offHandItem = selected
    ? equippedInSlot(character.items, "OFF_HAND", character.activeWeaponSet ?? 1)
    : null;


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
                  setDetailTab("flavor");
                  const slots = slotsFor(item, character);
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
                  {/* An equipped weapon also names its weapon set, but
                      only when it is Set II: Set I is the default, so
                      it needs no label. Without this, a Set II sword
                      would read as equipped even while Set I is the
                      set the doll is showing. */}
                  {selected.equippedSlot &&
                    ` · equipped (${SLOT_LABELS[selected.equippedSlot]}${selected.equippedSet === 2 ? ", Set II" : ""})`}
                </p>
              </IonText>
              {selected.notes && <p>{selected.notes}</p>}
              {/*
                FLAVOR / EFFECTS TABS
                ----------------------
                The description is split across two tabs instead of
                one long block: "Flavor" shows the description (what
                the item is), "Effects" shows the in-game rules (what
                it does). Only one is visible at a time, so neither
                turns into a wall of text. The tabs only appear when
                the item has at least one of the two written; an item
                with neither gets no tabs at all. A tab with nothing
                written yet says so plainly instead of showing a
                blank space, so "No effects written yet" means the
                item really has no effect text to show.
              */}
              {(selected.description || selected.effectText) && (
                <>
                  <IonSegment
                    value={detailTab}
                    onIonChange={(e) => setDetailTab(e.detail.value)}
                  >
                    <IonSegmentButton value="flavor">
                      <IonLabel>Flavor</IonLabel>
                    </IonSegmentButton>
                    <IonSegmentButton value="effects">
                      <IonLabel>Effects</IonLabel>
                    </IonSegmentButton>
                  </IonSegment>
                  {detailTab === "flavor"
                    ? selected.description
                      ? formatText(selected.description)
                      : <p>No flavor text written yet.</p>
                    : selected.effectText
                      ? formatText(selected.effectText)
                      : <p>No effects written yet.</p>}
                </>
              )}
              {/*
                PRICE AND TAGS
                --------------
                The price in gold (or a dash when nobody entered one),
                with the stack total beside it when there is more than
                one, and the tags as small chips. Either one only
                appears when the item actually has something to show.
              */}
              <p>
                Price: {formatPrice(selected.price)}
                {selected.quantity > 1 && selected.price !== null && selected.price !== undefined &&
                  ` (${formatPrice(selected.price * selected.quantity)} for the stack)`}
              </p>
              {selected.tags && selected.tags.length > 0 && (
                <div className="tagrow">
                  {sortedTags(selected.tags).map((tag) => (
                    <span key={tag.id ?? tag.name} className="tagchip">
                      {tag.name}
                    </span>
                  ))}
                </div>
              )}
              {/*
                CHARGES
                -------
                Shown only for an item that holds charges (a wand, a
                staff). The count reads "3 / 7 charges left", the Use
                charge button spends one (disabled at zero, so an empty
                wand cannot be spent), and Refill puts the count back
                to full. Both go through mutate(), so the sheet updates
                in place without closing.
              */}
              {hasCharges(selected) && (
                <div className="chargerow">
                  <p>
                    Charges: {selected.currentCharges ?? 0} / {selected.maxCharges}
                  </p>
                  <IonButton
                    size="small"
                    disabled={!selected.currentCharges || selected.currentCharges <= 0}
                    onClick={() => mutate(() => api.useCharge(selected.id))}
                  >
                    Use charge
                  </IonButton>
                  <IonButton
                    size="small"
                    fill="outline"
                    onClick={() => mutate(() => api.refillCharges(selected.id))}
                  >
                    Refill
                  </IonButton>
                </div>
              )}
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
              {/*
                QUANTITY STEPPER
                ----------------
                Adjust how many of this stack there are, without
                dropping the whole stack. The - and + buttons change
                it by one; the number in the middle can also be typed
                over, and it is sent when the box is left or Enter is
                pressed (see commitQty above). Setting it to 0 removes
                the stack entirely, the same as using the last potion.
              */}
              <div className="qtyrow">
                <IonLabel>Quantity</IonLabel>
                <IonButton
                  size="small"
                  fill="outline"
                  onClick={() => mutate(() => api.setQuantity(selected.id, selected.quantity - 1))}
                >
                  -
                </IonButton>
                <IonInput
                  type="number"
                  min="0"
                  step="1"
                  value={qtyText ?? String(selected.quantity)}
                  onIonInput={(e) => setQtyText(e.detail.value ?? "")}
                  onIonBlur={commitQty}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") commitQty();
                  }}
                />
                <IonButton
                  size="small"
                  fill="outline"
                  onClick={() => mutate(() => api.setQuantity(selected.id, selected.quantity + 1))}
                >
                  +
                </IonButton>
              </div>
              {/*
                THE ERROR LINE, INSIDE THE SHEET
                --------------------------------
                The screen also shows errors at its top, but this sheet
                covers the screen while it is open, so an error from a
                button here (for example, attuning a fourth item) would
                be hidden behind it. Showing it here too means the
                message is visible where the tap happened.
              */}
              {error && <p className="error">{error}</p>}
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
                  ATTUNE / UNATTUNE
                  -----------------
                  Only an item carrying the "attunement" tag gets this
                  button. An unattuned item offers Attune; an attuned
                  one offers Unattune instead. The sheet stays open
                  for both, so the button flips in place. At three
                  attuned items the backend refuses a fourth and the
                  error above tells the player to unattune from one
                  first. selected is re-read from the live character,
                  so the button flips as soon as the backend answers.
                */}
                {hasAttunementTag(selected) && (
                  selected.attunedSlot ? (
                    <IonButton
                      fill="outline"
                      onClick={() => mutate(() => api.unattuneItem(selected.id))}
                    >
                      Unattune
                    </IonButton>
                  ) : (
                    <IonButton
                      fill="outline"
                      onClick={() => mutate(() => api.attuneItem(selected.id))}
                    >
                      Attune
                    </IonButton>
                  )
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
              {selected.subcategory === "TWO_HANDED" &&
                selected.equippedSlot !== "MAIN_HAND" &&
                offHandItem && (
                  <IonText color="medium">
                    <p className="small">
                      This takes both hands: equipping it sends{" "}
                      {offHandItem.name} back to your backpack, and the off
                      hand stays blocked while it is held.
                    </p>
                  </IonText>
                )}
            </>
          )}
        </IonContent>
      </IonModal>

    </div>
  );
}
