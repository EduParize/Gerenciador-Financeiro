import type { ReactNode } from 'react'

function Svg({ children, size = 18 }: { children: ReactNode; size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {children}
    </svg>
  )
}

export const IconDashboard = () => (
  <Svg><rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" /><rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" /></Svg>
)
export const IconList = () => (
  <Svg><path d="M8 6h13M8 12h13M8 18h13" /><circle cx="3.5" cy="6" r="1" /><circle cx="3.5" cy="12" r="1" /><circle cx="3.5" cy="18" r="1" /></Svg>
)
export const IconRepeat = () => (
  <Svg><path d="M17 2l4 4-4 4" /><path d="M3 11V9a3 3 0 0 1 3-3h15" /><path d="M7 22l-4-4 4-4" /><path d="M21 13v2a3 3 0 0 1-3 3H3" /></Svg>
)
export const IconPiggy = () => (
  <Svg><path d="M19 10c0-3.3-3.1-6-7-6S5 6.7 5 10c0 1.7.8 3.2 2 4.3V19h3v-2h4v2h3v-4.7c.9-.8 1.6-1.8 1.9-2.9H21v-3h-2.1" /><path d="M9 4.5 8 2.5" /><circle cx="15" cy="9" r=".6" /></Svg>
)
export const IconGauge = () => (
  <Svg><path d="M12 14l4-4" /><path d="M3.5 18a9 9 0 1 1 17 0" /></Svg>
)
export const IconTarget = () => (
  <Svg><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="5" /><circle cx="12" cy="12" r="1" /></Svg>
)
export const IconTag = () => (
  <Svg><path d="M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L3 13V3h10l7.6 7.6a2 2 0 0 1 0 2.8z" /><circle cx="7.5" cy="7.5" r="1" /></Svg>
)
export const IconWallet = () => (
  <Svg><rect x="2" y="6" width="20" height="14" rx="2" /><path d="M16 13h2M2 10h20M6 6V4h12v2" /></Svg>
)
export const IconPlus = () => <Svg size={16}><path d="M12 5v14M5 12h14" /></Svg>
export const IconEdit = () => <Svg size={16}><path d="M12 20h9" /><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z" /></Svg>
export const IconTrash = () => (
  <Svg size={16}><path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6" /></Svg>
)
export const IconChevronLeft = () => <Svg size={16}><path d="M15 18l-6-6 6-6" /></Svg>
export const IconChevronRight = () => <Svg size={16}><path d="M9 18l6-6-6-6" /></Svg>
export const IconDownload = () => <Svg size={16}><path d="M12 3v12M7 10l5 5 5-5M5 21h14" /></Svg>
export const IconClose = () => <Svg size={16}><path d="M18 6L6 18M6 6l12 12" /></Svg>
