import { useQuery } from '@tanstack/react-query'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { getHealth } from '@/lib/api/resources'
import { backendLinks, config } from '@/lib/config'
import { cn } from '@/lib/utils'

type Status = 'up' | 'down' | 'unreachable' | 'loading'

const statusStyle: Record<Status, { label: string; dot: string }> = {
  up: { label: 'Backend attivo', dot: 'bg-emerald-500' },
  down: { label: 'Backend degradato', dot: 'bg-amber-500' },
  unreachable: { label: 'Backend non raggiungibile', dot: 'bg-red-500' },
  loading: { label: 'Verifica in corso', dot: 'bg-muted-foreground animate-pulse' },
}

/** Indicatore nella toolbar: interroga la readiness ogni 15 secondi e ne mostra i componenti. */
export function BackendStatus() {
  const health = useQuery({
    queryKey: ['health'],
    queryFn: ({ signal }) => getHealth(signal),
    refetchInterval: 15_000,
    retry: false,
  })

  const status: Status = health.isPending
    ? 'loading'
    : health.isError
      ? 'unreachable'
      : health.data.status === 'UP'
        ? 'up'
        : 'down'
  const { label, dot } = statusStyle[status]

  return (
    <Popover>
      <PopoverTrigger asChild>
        <Button variant="ghost" size="sm" aria-label={label} className="gap-2">
          <span className={cn('size-2.5 rounded-full', dot)} />
          <span className="hidden text-xs lg:inline">{label}</span>
        </Button>
      </PopoverTrigger>
      <PopoverContent align="end" className="w-72">
        <div className="space-y-3 text-sm">
          <div>
            <p className="font-medium">{label}</p>
            <p className="truncate text-xs text-muted-foreground">{config.apiBaseUrl}</p>
          </div>
          {health.data && (
            <ul className="space-y-1">
              {Object.entries(health.data.components).map(([name, { status: componentStatus }]) => (
                <li key={name} className="flex items-center justify-between gap-2">
                  <span className="truncate">{name}</span>
                  <span
                    className={cn(
                      'text-xs font-medium',
                      componentStatus === 'UP' ? 'text-emerald-600 dark:text-emerald-400' : 'text-red-600',
                    )}
                  >
                    {componentStatus}
                  </span>
                </li>
              ))}
            </ul>
          )}
          {health.isError && (
            <p className="text-xs text-muted-foreground">
              Avvia il backend (mvn spring-boot:run) e verifica che CORS consenta questa origine.
            </p>
          )}
          <a href={backendLinks.health} target="_blank" rel="noreferrer" className="text-xs underline">
            Apri il dettaglio
          </a>
        </div>
      </PopoverContent>
    </Popover>
  )
}
