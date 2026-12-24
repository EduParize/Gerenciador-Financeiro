import { useState, type ReactNode } from 'react'
import { currentMonth } from './month'
import { MonthContext } from './MonthContext'

export function MonthProvider({ children }: { children: ReactNode }) {
  const [month, setMonth] = useState(currentMonth)
  return <MonthContext.Provider value={{ month, setMonth }}>{children}</MonthContext.Provider>
}
