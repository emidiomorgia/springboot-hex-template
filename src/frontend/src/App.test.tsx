import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import App from '@/App'
import { jsonResponse, mockFetch, renderWithProviders } from '@/test/utils'

const emptyPage = { items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }

function backend() {
  return mockFetch((url) =>
    url.pathname === '/actuator/health/readiness'
      ? jsonResponse({ status: 'UP', components: { db: { status: 'UP' }, kafka: { status: 'DOWN' } } })
      : jsonResponse(emptyPage),
  )
}

describe('App', () => {
  it('mostra nel menù laterale le funzionalità di ogni sezione', () => {
    backend()
    renderWithProviders(<App />)

    for (const path of [
      '/imperative/products',
      '/imperative/suppliers',
      '/imperative/category-insights',
      '/ddd/reservations',
    ]) {
      expect(document.querySelector(`a[href="${path}"]`)).not.toBeNull()
    }
    expect(screen.getByText('Imperativo', { selector: '[data-sidebar="group-label"]' })).toBeInTheDocument()
    expect(screen.getByText('DDD + CQS', { selector: '[data-sidebar="group-label"]' })).toBeInTheDocument()
  })

  it('naviga alla sezione scelta e aggiorna il breadcrumb', async () => {
    const user = userEvent.setup()
    backend()
    renderWithProviders(<App />)

    const link = document.querySelector<HTMLAnchorElement>('a[href="/imperative/suppliers"]')!
    await user.click(link)

    expect(await screen.findByRole('heading', { name: 'Fornitori' })).toBeInTheDocument()
    const breadcrumb = screen.getByRole('navigation', { name: /breadcrumb/i })
    expect(within(breadcrumb).getByText('CRUD MongoDB · Fornitori')).toBeInTheDocument()
  })

  it('mostra il dettaglio della readiness del backend', async () => {
    const user = userEvent.setup()
    backend()
    renderWithProviders(<App />)

    await user.click(await screen.findByRole('button', { name: 'Backend attivo' }))

    expect(screen.getByText('db').parentElement).toHaveTextContent('UP')
    expect(screen.getByText('kafka').parentElement).toHaveTextContent('DOWN')
  })

  it('reindirizza un path sconosciuto alla panoramica', async () => {
    backend()
    renderWithProviders(<App />, { route: '/non-esiste' })
    expect(await screen.findByRole('heading', { name: 'Panoramica' })).toBeInTheDocument()
  })
})
