import type { ColorSlot } from '../api/types'
import { COLOR_NAMES, COLOR_SLOTS, slotColor } from '../lib/colors'

export function ColorPicker({ value, onChange }: { value: number; onChange: (slot: ColorSlot) => void }) {
  return (
    <div className="color-picker" role="radiogroup" aria-label="Cor">
      {COLOR_SLOTS.map((slot) => (
        <button
          key={slot}
          type="button"
          role="radio"
          aria-checked={value === slot}
          aria-label={COLOR_NAMES[slot - 1]}
          title={COLOR_NAMES[slot - 1]}
          style={{ background: slotColor(slot) }}
          onClick={() => onChange(slot)}
        />
      ))}
    </div>
  )
}
