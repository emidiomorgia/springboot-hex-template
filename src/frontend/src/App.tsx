import { lazy } from 'react'
import { Navigate, Route, Routes } from 'react-router'
import { AppLayout } from '@/components/layout/app-layout'

// Una chunk per pagina: il layout si carica subito, le sezioni al primo accesso.
const HomePage = lazy(() => import('@/features/home/home-page').then((m) => ({ default: m.HomePage })))
const ProductsPage = lazy(() => import('@/features/products/products-page').then((m) => ({ default: m.ProductsPage })))
const SuppliersPage = lazy(() =>
  import('@/features/suppliers/suppliers-page').then((m) => ({ default: m.SuppliersPage })),
)
const CategoryInsightsPage = lazy(() =>
  import('@/features/insights/category-insights-page').then((m) => ({ default: m.CategoryInsightsPage })),
)
const ReservationsPage = lazy(() =>
  import('@/features/reservations/reservations-page').then((m) => ({ default: m.ReservationsPage })),
)

export default function App() {
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route index element={<HomePage />} />
        <Route path="imperative">
          <Route index element={<Navigate to="products" replace />} />
          <Route path="products" element={<ProductsPage mode="imperative" />} />
          <Route path="suppliers" element={<SuppliersPage mode="imperative" />} />
          <Route path="category-insights" element={<CategoryInsightsPage mode="imperative" />} />
        </Route>
        <Route path="ddd">
          <Route index element={<Navigate to="reservations" replace />} />
          <Route path="reservations" element={<ReservationsPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
