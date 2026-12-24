import type { ColorSlot } from '../api/types'

export const COLOR_SLOTS: ColorSlot[] = [1, 2, 3, 4, 5, 6, 7, 8]
export const COLOR_NAMES = ['Azul', 'Laranja', 'Verde-água', 'Amarelo', 'Rosa', 'Verde', 'Violeta', 'Vermelho']

/** Cor da paleta categórica (troca sozinha no modo escuro via CSS). */
export const slotColor = (slot: number) => `var(--series-${slot})`

/** Slot 4 (amarelo) é claro demais para texto branco por cima. */
export const slotInk = (slot: number) => (slot === 4 ? '#0b0b0b' : '#ffffff')
