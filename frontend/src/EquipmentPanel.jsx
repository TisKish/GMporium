import { useState } from "react";
import {
  IonButton,
  IonButtons,
  IonContent,
  IonHeader,
  IonItem,
  IonLabel,
  IonList,
  IonModal,
  IonText,
  IonTitle,
  IonToolbar,
} from "@ionic/react";
import { api } from "./api";
import {
  SLOT_LABELS,
  SLOTS,
  canEquip,
  slotAcceptsText,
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
 * - Tap an EQUIPPED item to unequip it. It goes back to the backpack.
 * - Tap an EMPTY slot to open the slot picker (the modal below). The
 *   picker lists only the backpack items that actually fit that slot,
 *   using the same (category, subcategory) rules as the backend. For
 *   example, the head slot lists GEAR + HEAD helmets and ARMOR + HEAD
 *   helmets, and nothing else. Tapping one equips it. If the slot was
 *   already full, the old item swaps back to the backpack.
 * - If a slot has no fitting items in the backpack, the picker says so
 *   plainly, instead of showing an empty list with no explanation.
 *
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
  RING_1: "ring1",
  RING_2: "ring2",
  MAIN_HAND: "mainhand",
  OFF_HAND: "offhand",
};

export default function EquipmentPanel({ character, onChange }) {
  const [error, setError] = useState("");
  const [pickSlot, setPickSlot] = useState(null);

  /*
   * MUTATE: RUN A BACKEND CHANGE, THEN UPDATE THE SCREEN
   * ---------------------------------------------------
   * Same helper as in CategoryView: call the backend, wait for the
   * updated character, and hand it to onChange() in App.jsx, which
   * swaps it into the list. If the backend says no (for example, the
   * item does not fit the slot after all), the error is shown at the
   * top instead of crashing.
   */
  async function mutate(fn) {
    setError("");
    try {
      onChange(await fn());
      setPickSlot(null);
    } catch (e) {
      setError(e.message);
    }
  }

  /*
   * THE EQUIPPED ITEMS, BY SLOT
   * ---------------------------
   * Build a small lookup table from slot name to the item in it, by
   * going through the character's items once and keeping only the ones
   * with an equippedSlot set. A slot with no entry in this table is
   * empty. This is what the doll boxes read from.
   */
  const equipped = {};
  character.items.forEach((i) => {
    if (i.equippedSlot) equipped[i.equippedSlot] = i;
  });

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
   * unequips the item. If the slot is empty, the box says "Empty" and
   * tapping it opens the slot picker for that slot.
   */
  function slotBox(slot) {
    const item = equipped[slot];
    return (
      <div
        key={slot}
        className={`dollslot ${item ? "filled" : "empty"}`}
        style={{ gridArea: SLOT_AREAS[slot] }}
        title={item ? "Click to unequip" : `Click to equip a ${SLOT_LABELS[slot]} item`}
        onClick={() =>
          item
            ? mutate(() => api.unequipItem(item.id))
            : setPickSlot(slot)
        }
      >
        <span className="slotlabel">{SLOT_LABELS[slot]}</span>
        {item ? (
          <span className={`slotitem rarity-${item.rarity.toLowerCase()}`}>
            {item.name}
          </span>
        ) : (
          <span className="slotempty">Empty</span>
        )}
      </div>
    );
  }

  return (
    <div>
      {error && <p className="error">{error}</p>}

      {/*
        THE DOLL GRID
        -------------
        The paper doll itself: one box per slot, arranged around the
        portrait in the middle (the layout comes from the .doll CSS
        grid in index.css). SLOTS is the list of the twelve slots in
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
          Tap an equipped item to unequip it. Tap an empty slot to see
          what fits there.
        </p>
      </IonText>

      {/*
        THE SLOT PICKER (MODAL)
        -----------------------
        Opens when you tap an empty slot. Its title names the slot, and
        the line under it states the rule in plain words, so the rule
        is visible: for example, the head slot says it accepts GEAR
        Head and ARMOR Head. Below that is the list of backpack items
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
    </div>
  );
}
