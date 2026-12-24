import { NavLink, Outlet } from 'react-router-dom'
import { IconDashboard, IconGauge, IconList, IconPiggy, IconRepeat, IconTag, IconTarget, IconWallet } from './icons'

const links = [
  { to: '/', label: 'Visão geral', icon: <IconDashboard /> },
  { to: '/transacoes', label: 'Transações', icon: <IconList /> },
  { to: '/fixos', label: 'Fixos', icon: <IconRepeat /> },
  { to: '/orcamentos', label: 'Orçamentos', icon: <IconGauge /> },
  { to: '/cofrinhos', label: 'Cofrinhos', icon: <IconPiggy /> },
  { to: '/metas', label: 'Metas', icon: <IconTarget /> },
  { to: '/categorias', label: 'Categorias', icon: <IconTag /> },
  { to: '/contas', label: 'Contas', icon: <IconWallet /> },
]

export function Layout() {
  return (
    <div className="app">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark" aria-hidden="true">R$</div>
          <span>Gerenciador Financeiro</span>
        </div>
        <nav className="nav" aria-label="Principal">
          {links.map((l) => (
            <NavLink key={l.to} to={l.to} end={l.to === '/'}>
              {l.icon}
              {l.label}
            </NavLink>
          ))}
        </nav>
      </aside>
      <main className="main">
        <Outlet />
      </main>
    </div>
  )
}
