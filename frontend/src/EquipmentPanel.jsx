import { useState } from "react";
import {
  IonButton,
  IonButtons,
  IonCard,
  IonCardContent,
  IonCardHeader,
  IonCardSubtitle,
  IonCardTitle,
  IonContent,
  IonHeader,
  IonItem,
  IonLabel,
  IonList,
  IonModal,
  IonSegment,
  IonSegmentButton,
  IonText,
  IonTitle,
  IonToolbar,
} from "@ionic/react";
import { api } from "./api";
import {
  CATEGORY_LABELS,
  MAX_ATTUNED_ITEMS,
  SLOT_LABELS,
  SLOTS,
  SUBCATEGORY_LABELS,
  attunedInSlot,
  attunedItems,
  canEquip,
  equippedInSlot,
  formatPrice,
  formatText,
  hasAttunementTag,
  hasCharges,
  isOffHandBlocked,
  slotAcceptsText,
  sortedTags,
} from "./inventory";

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the Equipment screen: the Diablo-style paper doll. It shows
 * the character as a set of slots arranged around a portrait, with the
 * item currently in each slot written inside its box. Empty slots say
 * "Empty". It only shows what is EQUIPPED. The backpack lives on the
 * Inventory screens; this screen is for what is worn or held.
 *
 * HOW TO CHANGE WHAT IS EQUIPPED
 * ------------------------------
 * - Tap an EQUIPPED item to see its details first: a sheet with the
 *   description, price, and tags, and an Unequip button. Nothing is
 *   unequipped until you tap that button, so you can check what you
 *   are holding before you take it off. If the item holds charges,
 *   the sheet also shows the count with Use charge and Refill
 *   buttons, which update in place and leave the sheet open.
 * - Tap an EMPTY slot to open the slot picker (the modal below). The
 *   picker lists only the backpack items that actually fit that slot,
 *   using the same (category, subcategory) rules as the backend. For
 *   example, the head slot lists GEAR + HEAD helmets
 *   helmets, and nothing else. Tapping one equips it. If the slot was
 *   already full, the old item swaps back to the backpack.
 * - If a slot has no fitting items in the backpack, the picker says so
 *   plainly, instead of showing an empty list with no explanation.
 *
 * ATTUNEMENT (BELOW THE DOLL)
 * ---------------------------
 * Under the doll sits the attunement window: three slots, one per
 * attuned item a character may hold. Tapping a filled slot opens
 * that item's detail sheet, where the Unattune button lives.
 * Attuning itself happens on a detail sheet (here or on the
 * Inventory screens): only an item carrying the "attunement" tag
 * gets an Attune button, and at three attuned items the backend
 * refuses a fourth, telling the player to unattune from one first.
 *
 * WEAPON SETS (DIABLO-STYLE)
 * --------------------------
 * The two hand slots, main hand and off hand, each hold TWO weapons:
 * Set I and Set II. The switch above the doll flips between them.
 * Only the hands change: armor, rings, and everything else is shared,
 * so a helmet is the same helmet on both sets. Switching never moves
 * an item to the backpack; both sets stay equipped, and the doll just
 * shows the active one. Equipping a weapon always puts it in the
 * ACTIVE set, and the picker never offers a weapon that is already
 * equipped in the other set, because one weapon cannot be in both.
 * The picker is the point of this screen: you never have to guess
 * whether a helmet fits the head slot. If it is offered, it fits. If
 * it is not offered, it does not, and the picker tells you what the
 * slot accepts.
 */

// Grid position of each slot on the paper doll (Diablo layout: slots
// arranged around a center portrait).
const SLOT_AREAS = {
  HEAD: "head",
  NECK: "neck",
  SHOULDERS: "shoulders",
  CHEST: "chest",
  HANDS: "hands",
  WAIST: "waist",
  LEGS: "legs",
  FEET: "feet",
  CLOTHES: "clothes",
  RING_1: "ring1",
  RING_2: "ring2",
  MAIN_HAND: "mainhand",
  OFF_HAND: "offhand",
};

export default function EquipmentPanel({ character, onChange }) {
  const [error, setError] = useState("");
  const [pickSlot, setPickSlot] = useState(null);
  // detailItem: the equipped item whose detail sheet is open, or null
  // when no sheet is open. Tapping an equipped item on the doll sets
  // this; closing the sheet (or unequipping) clears it again.
  const [detailItem, setDetailItem] = useState(null);
  // Which tab of the detail sheet is showing: "flavor" (the
  // description) or "effects" (the in-game rules). It is reset to
  // flavor every time a different item is opened, so a new sheet never
  // opens on the tab the last item was left on.
  const [detailTab, setDetailTab] = useState("flavor");

  /*
   * MUTATE: RUN A BACKEND CHANGE, THEN UPDATE THE SCREEN
   * ---------------------------------------------------
   * Same helper as in CategoryView: call the backend, wait for the
   * updated character, and hand it to onChange() in App.jsx, which
   * swaps it into the list. If the backend says no (for example, the
   * item does not fit the slot after all), the error is shown at the
   * top instead of crashing.
   * It answers true when the change worked and false when it failed,
   * so a caller that opens something (like the detail sheet) can
   * decide whether to close it: close on success, stay open on
   * failure so the error stays visible.
   */
  async function mutate(fn) {
    setError("");
    try {
      onChange(await fn());
      setPickSlot(null);
      return true;
    } catch (e) {
      setError(e.message);
      return false;
    }
  }

  /*
   * THE EQUIPPED ITEMS, BY SLOT
   * ---------------------------
   * Build a small lookup table from slot name to the item in it, using
   * equippedInSlot() in inventory.js. That helper does the weapon-set
   * check for us: a hand slot shows only the weapon in the ACTIVE set,
   * so Set II's sword stays hidden while Set I is active, even though
   * it is still equipped. Armor has no sets, so it shows whenever it
   * is equipped. A slot with no entry in this table is empty. This is
   * what the doll boxes read from.
   */
  const equipped = {};
  SLOTS.forEach((slot) => {
    const item = equippedInSlot(
      character.items,
      slot,
      character.activeWeaponSet ?? 1
    );
    if (item) equipped[slot] = item;
  });

  // Whether the off hand is blocked right now: true while a
  // two-handed weapon is held in the ACTIVE set's main hand. Read
  // once here and reused by every doll box below.
  const offHandBlocked = isOffHandBlocked(character);

  /*
   * THE ITEMS THE PICKER MAY OFFER FOR THE OPEN SLOT
   * ------------------------------------------------
   * Only backpack items (nothing already equipped elsewhere), and only
   * items whose (category, subcategory) pair the open slot accepts.
   * canEquip() in inventory.js does the pair check, mirroring the
   * backend's SLOT_RULES. When no slot is open, this list is empty.
   */
  const pickable =
    pickSlot === null
      ? []
      : character.items.filter((i) => !i.equippedSlot && canEquip(i, pickSlot));

  /*
   * ONE DOLL BOX
   * ------------
   * Renders a single slot on the doll. If the slot holds an item, the
   * box shows the item's name in its rarity color and tapping it
   * opens the detail sheet for that item, where the Unequip button
   * lives. Nothing is unequipped from the doll directly any more:
   * you always see the description first. If the slot is empty, the
   * box says "Empty" and tapping it opens the slot picker for that
   * slot.
   */
  function slotBox(slot) {
    const item = equipped[slot];
    // THE BLOCKED OFF HAND: while a two-handed weapon is held in the
    // main hand, the off hand is blocked, not empty. It shows
    // "Blocked" and tapping it does nothing: there is nothing to
    // equip there until the two-hander comes off. The block follows
    // the active weapon set, so Set II's greatsword does not block
    // Set I's off hand.
    const blocked = slot === "OFF_HAND" && offHandBlocked;
    return (
      <div
        key={slot}
        className={`dollslot ${item ? "filled" : blocked ? "blocked" : "empty"}`}
        style={{ gridArea: SLOT_AREAS[slot] }}
        title={
          item
            ? "Click to see details"
            : blocked
              ? "Blocked by a two-handed weapon"
              : `Click to equip a ${SLOT_LABELS[slot]} item`
        }
        onClick={() => {
          if (item) {
            setDetailItem(item);
            setDetailTab("flavor");
          } else if (!blocked) {
            setPickSlot(slot);
          }
        }}
      >
        <span className="slotlabel">{SLOT_LABELS[slot]}</span>
        {item ? (
          <span className={`slotitem rarity-${item.rarity.toLowerCase()}`}>
            {item.name}
          </span>
        ) : blocked ? (
          <span className="slotempty">Blocked</span>
        ) : (
          <span className="slotempty">Empty</span>
        )}
      </div>
    );
  }

  // The equipped item on the detail sheet, re-read from the live
  // character on every render. detailItem itself is a snapshot taken
  // when the slot was tapped, so after a charge is spent the sheet
  // would keep showing the old count. This lookup stays current, so
  // the charge count (and the attunement state) updates in place
  // while the sheet stays open.
  const liveDetailItem = detailItem
    ? character.items.find((i) => i.id === detailItem.id) ?? detailItem
    : null;

  // The character's attuned items, in slot order, for the attunement
  // window below the doll and its "N / 3 attuned" count.
  const attuned = attunedItems(character);

  return (
    <div>
      {error && <p className="error">{error}</p>}

      {/*
        THE WEAPON SET SWITCH
        ---------------------
        Set I / Set II, Diablo-style. The segment is controlled by the
        character's activeWeaponSet: tapping a set calls the backend,
        which flips that number and returns the updated character, and
        the doll below re-renders with the other set's weapons. If the
        call fails, the character does not change, so the segment snaps
        back to the set that is actually active. Only the two hand
        slots change; armor, rings, and everything else stays put.
      */}
      <IonSegment
        value={String(character.activeWeaponSet ?? 1)}
        onIonChange={(e) =>
          mutate(() =>
            api.switchWeaponSet(character.id, Number(e.detail.value))
          )
        }
      >
        <IonSegmentButton value="1">
          <IonLabel>Set I</IonLabel>
        </IonSegmentButton>
        <IonSegmentButton value="2">
          <IonLabel>Set II</IonLabel>
        </IonSegmentButton>
      </IonSegment>
      <IonText color="medium">
        <p className="small">
          Switching swaps your main hand and off hand. Everything else
          stays put.
        </p>
      </IonText>

      {/*
        THE DOLL GRID
        -------------
        The paper doll itself: one box per slot, arranged around the
        portrait in the middle (the layout comes from the .doll CSS
        grid in index.css). SLOTS is the list of the thirteen slots in
        doll order, and slotBox() above renders one box for each. The
        portrait in the middle shows the character's first initial.
      */}
      <div className="doll">
        {SLOTS.map(slotBox)}
        <div className="portrait">
          <span>{character.name.charAt(0)}</span>
          <small>{character.name}</small>
        </div>
      </div>
      <IonText color="medium">
        <p className="small">
          Tap an equipped item to see its details. Tap an empty slot to see
          what fits there.
        </p>
      </IonText>

      {/*
        THE ATTUNEMENT WINDOW
        ---------------------
        Three slots, one per attuned item a character may hold. A
        filled slot names its item; tapping it opens that item's
        detail sheet, where the Unattune button lives. An empty slot
        is dashed and does nothing when tapped: attuning happens on a
        detail sheet, not here. At three attuned items the line under
        the slots says so, so the limit is visible before anyone tries
        a fourth.
      */}
      <IonCard className="attunecard">
        <IonCardHeader>
          <IonCardTitle>Attunement</IonCardTitle>
          <IonCardSubtitle>
            {attuned.length} / {MAX_ATTUNED_ITEMS} attuned
          </IonCardSubtitle>
        </IonCardHeader>
        <IonCardContent>
          <div className="attuneslots">
            {[1, 2, 3].map((slot) => {
              const item = attunedInSlot(character, slot);
              return (
                <div
                  key={slot}
                  className={`dollslot ${item ? "filled" : "empty"}`}
                  onClick={() => {
                    if (item) {
                      setDetailItem(item);
                      setDetailTab("flavor");
                    }
                  }}
                >
                  <span className="slotlabel">Slot {slot}</span>
                  {item ? (
                    <span className={`slotitem rarity-${item.rarity.toLowerCase()}`}>
                      {item.name}
                    </span>
                  ) : (
                    <span className="slotempty">Empty</span>
                  )}
                </div>
              );
            })}
          </div>
          {attuned.length >= MAX_ATTUNED_ITEMS && (
            <IonText color="medium">
              <p className="small">
                Attuned to 3 items. Unattune from one to attune another.
              </p>
            </IonText>
          )}
        </IonCardContent>
      </IonCard>

      {/*
        THE SLOT PICKER (MODAL)
        -----------------------
        Opens when you tap an empty slot. Its title names the slot, and
        the line under it states the rule in plain words, so the rule
        is visible: for example, the head slot says it accepts GEAR
        Head. Below that is the list of backpack items
        that fit. Tapping one equips it into the slot and closes the
        picker. If nothing fits, the list is replaced by a message
        telling you to add a fitting item from the Inventory screens.
      */}
      <IonModal isOpen={pickSlot !== null} onDidDismiss={() => setPickSlot(null)}>
        <IonHeader>
          <IonToolbar>
            <IonTitle>
              {pickSlot ? `Equip: ${SLOT_LABELS[pickSlot]}` : "Equip"}
            </IonTitle>
            <IonButtons slot="end">
              <IonButton onClick={() => setPickSlot(null)}>Close</IonButton>
            </IonButtons>
          </IonToolbar>
        </IonHeader>
        <IonContent className="ion-padding">
          {pickSlot && (
            <>
              <IonText color="medium">
                <p>Accepts: {slotAcceptsText(pickSlot)}</p>
              </IonText>
              {pickable.length === 0 ? (
                <p className="muted">
                  Nothing in the backpack fits this slot. Add a fitting
                  item from the Inventory screens first.
                </p>
              ) : (
                <IonList>
                  {pickable.map((item) => (
                    <IonItem
                      key={item.id}
                      button
                      onClick={() => mutate(() => api.equipItem(item.id, pickSlot))}
                    >
                      <IonLabel>
                        {item.name}
                        {item.quantity > 1 && ` ×${item.quantity}`}
                        <p>
                          {item.category} · {item.subcategory || "NONE"} · {item.weight} lb
                        </p>
                      </IonLabel>
                    </IonItem>
                  ))}
                </IonList>
              )}
            </>
          )}
        </IonContent>
      </IonModal>

      {/*
        THE EQUIPPED ITEM DETAIL SHEET (MODAL)
        --------------------------------------
        Opens when you tap an equipped item on the doll. It shows the
        item's details first, flavor text, effects, price, and tags, in
        the same layout as the detail sheet on the Inventory screens,
        and only then offers the Unequip button. Tapping Unequip sends
        the item back to the backpack and closes the sheet, but only
        when the backend says it worked: if it fails, the sheet stays
        open and the error shows at the top. Close just shuts the sheet
        and changes nothing.
      */}
      <IonModal isOpen={detailItem !== null} onDidDismiss={() => setDetailItem(null)}>
        <IonHeader>
          <IonToolbar>
            <IonTitle>{detailItem?.name}</IonTitle>
            <IonButtons slot="end">
              <IonButton onClick={() => setDetailItem(null)}>Close</IonButton>
            </IonButtons>
          </IonToolbar>
        </IonHeader>
        <IonContent className="ion-padding">
          {detailItem && (
            <>
              <IonText color="medium">
                <p>
                  {detailItem.rarity.charAt(0) + detailItem.rarity.slice(1).toLowerCase()} ·{" "}
                  {CATEGORY_LABELS[detailItem.category]} ·{" "}
                  {SUBCATEGORY_LABELS[detailItem.subcategory || "NONE"]} ·{" "}
                  {detailItem.weight} lb each
                  {detailItem.equippedSlot &&
                    ` · equipped (${SLOT_LABELS[detailItem.equippedSlot]})`}
                </p>
              </IonText>
              {detailItem.notes && <p>{detailItem.notes}</p>}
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
              {(detailItem.description || detailItem.effectText) && (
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
                    ? detailItem.description
                      ? formatText(detailItem.description)
                      : <p>No flavor text written yet.</p>
                    : detailItem.effectText
                      ? formatText(detailItem.effectText)
                      : <p>No effects written yet.</p>}
                </>
              )}
              <p>Price: {formatPrice(detailItem.price)}</p>
              {detailItem.tags && detailItem.tags.length > 0 && (
                <div className="tagrow">
                  {sortedTags(detailItem.tags).map((tag) => (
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
                staff). The count reads from liveDetailItem, so it
                updates in place after a charge is spent. The Use
                charge button spends one (disabled at zero), and
                Refill puts the count back to full. The sheet stays
                open for both, unlike Unequip below, which closes it.
              */}
              {hasCharges(detailItem) && liveDetailItem && (
                <div className="chargerow">
                  <p>
                    Charges: {liveDetailItem.currentCharges ?? 0} / {detailItem.maxCharges}
                  </p>
                  <IonButton
                    size="small"
                    disabled={!liveDetailItem.currentCharges || liveDetailItem.currentCharges <= 0}
                    onClick={() => mutate(() => api.useCharge(detailItem.id))}
                  >
                    Use charge
                  </IonButton>
                  <IonButton
                    size="small"
                    fill="outline"
                    onClick={() => mutate(() => api.refillCharges(detailItem.id))}
                  >
                    Refill
                  </IonButton>
                </div>
              )}
              {/*
                THE ERROR LINE, INSIDE THE SHEET
                --------------------------------
                The panel also shows errors at its top, but this sheet
                covers the screen while it is open, so an error from a
                button here (for example, attuning a fourth item) would
                be hidden behind it. Showing it here too means the
                message is visible where the tap happened.
              */}
              {error && <p className="error">{error}</p>}
              <div className="row" style={{ marginTop: "1rem" }}>
                {/*
                  ATTUNE / UNATTUNE
                  -----------------
                  Only an item carrying the "attunement" tag gets this
                  button. An unattuned item offers Attune; an attuned
                  one offers Unattune instead. The sheet stays open
                  for both, so the button flips in place. At three
                  attuned items the backend refuses a fourth and the
                  error above tells the player to unattune from one
                  first. The state reads from liveDetailItem, so the
                  button flips as soon as the backend answers.
                */}
                {hasAttunementTag(detailItem) && liveDetailItem && (
                  liveDetailItem.attunedSlot ? (
                    <IonButton
                      fill="outline"
                      onClick={() => mutate(() => api.unattuneItem(detailItem.id))}
                    >
                      Unattune
                    </IonButton>
                  ) : (
                    <IonButton
                      fill="outline"
                      onClick={() => mutate(() => api.attuneItem(detailItem.id))}
                    >
                      Attune
                    </IonButton>
                  )
                )}
                <IonButton
                  onClick={async () => {
                    if (await mutate(() => api.unequipItem(detailItem.id))) {
                      setDetailItem(null);
                    }
                  }}
                >
                  Unequip
                </IonButton>
                <IonButton fill="clear" onClick={() => setDetailItem(null)}>
                  Close
                </IonButton>
              </div>
            </>
          )}
        </IonContent>
      </IonModal>
    </div>
  );
}
