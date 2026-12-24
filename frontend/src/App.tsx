import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { Layout } from './components/Layout'
import { MonthProvider } from './lib/MonthProvider'
import { BudgetsPage } from './pages/BudgetsPage'
import { CategoriesPage } from './pages/CategoriesPage'
import { DashboardPage } from './pages/DashboardPage'
import { GoalsPage } from './pages/GoalsPage'
import { PiggyBanksPage } from './pages/PiggyBanksPage'
import { RecurrencesPage } from './pages/RecurrencesPage'
import { TransactionsPage } from './pages/TransactionsPage'
import { WalletsPage } from './pages/WalletsPage'

export default function App() {
  return (
    <MonthProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<DashboardPage />} />
            <Route path="transacoes" element={<TransactionsPage />} />
            <Route path="fixos" element={<RecurrencesPage />} />
            <Route path="orcamentos" element={<BudgetsPage />} />
            <Route path="cofrinhos" element={<PiggyBanksPage />} />
            <Route path="metas" element={<GoalsPage />} />
            <Route path="categorias" element={<CategoriesPage />} />
            <Route path="contas" element={<WalletsPage />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </MonthProvider>
  )
}
