import OrderStatusBadge from '../../../components/OrderStatusBadge'

function StatusIcon({ variant }) {
  if (variant === 'confirmed') {
    return (
      <svg className={`confirmed-icon confirmed-icon--${variant}`} width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M22 11.08V12a10 10 0 11-5.93-9.14" />
        <path d="M22 4L12 14.01l-3-3" />
      </svg>
    )
  }
  if (variant === 'processing' || variant === 'pending') {
    return (
      <svg className={`confirmed-icon confirmed-icon--${variant}`} width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="12" cy="12" r="10" />
        <path d="M12 6v6l4 2" />
      </svg>
    )
  }
  return (
    <svg className={`confirmed-icon confirmed-icon--${variant}`} width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10" />
      <path d="M15 9l-6 6M9 9l6 6" />
    </svg>
  )
}

export default function ConfirmedOrder({
  order,
  onBackToCatalog,
  canRetry = false,
  onRetry,
  retrying = false,
  timedOut = false,
}) {
  const date = new Date(order.createdAt)
  const paymentStatus = order.latestPaymentStatus
  const confirmed = order.status === 'CONFIRMED' || paymentStatus === 'APPROVED'
  const cancelled = order.status === 'CANCELLED'
  const processing = !confirmed && !cancelled && (paymentStatus === 'PENDING' || paymentStatus === 'PROCESSING')
  const rejected = !confirmed && !cancelled && !processing && paymentStatus === 'REJECTED'

  let variant = 'pending'
  let title = 'Pago pendiente'
  let message = 'La orden quedó pendiente. Podés reintentar el pago.'
  if (confirmed) {
    variant = 'confirmed'
    title = '¡Compra realizada!'
    message = 'Tu pago fue aprobado y la orden está confirmada.'
  } else if (cancelled) {
    variant = 'cancelled'
    title = 'Orden cancelada'
    message = 'La orden fue cancelada o expiró.'
  } else if (processing) {
    variant = 'processing'
    title = 'Pago en proceso'
    message = 'Mercado Pago está confirmando el pago. Esta página se actualiza automáticamente.'
  } else if (rejected) {
    variant = 'rejected'
    title = 'Pago no completado'
    message = 'La tarjeta fue rechazada. Podés reintentar el pago.'
  }

  return (
    <div className="confirmed-order">
      <div className="confirmed-header">
        <StatusIcon variant={variant} />
        <h2>{title}</h2>
        <p className="confirmed-message">{message}</p>
      </div>

      <div className="confirmed-meta">
        <div className="confirmed-meta-row">
          <span className="confirmed-meta-label">Nro. de orden</span>
          <span className="confirmed-number">#{order.id}</span>
        </div>
        <div className="confirmed-meta-row">
          <span className="confirmed-meta-label">Fecha</span>
          <span>{date.toLocaleDateString()} {date.toLocaleTimeString()}</span>
        </div>
        <div className="confirmed-meta-row">
          <span className="confirmed-meta-label">Estado</span>
          <OrderStatusBadge status={order.status} type="order" />
        </div>
        {paymentStatus && (
          <div className="confirmed-meta-row">
            <span className="confirmed-meta-label">Pago</span>
            <OrderStatusBadge status={paymentStatus} type="payment" />
          </div>
        )}
        {order.shipment && (
          <>
            <div className="confirmed-meta-row">
              <span className="confirmed-meta-label">Envío</span>
              <span>{order.shipment.status}</span>
            </div>
            {order.shipment.trackingCode && (
              <div className="confirmed-meta-row">
                <span className="confirmed-meta-label">Seguimiento</span>
                <span className="confirmed-number">{order.shipment.trackingCode}</span>
              </div>
            )}
          </>
        )}
      </div>

      <div className="confirmed-items">
        <h3>Productos</h3>
        {order.items.map((item, i) => (
          <div key={i} className="confirmed-item">
            <div className="confirmed-item-info">
              <p className="confirmed-item-title">{item.productTitle}</p>
              <p className="confirmed-item-unit">${item.unitPrice} × {item.quantity}</p>
            </div>
            <p className="confirmed-item-subtotal">${(item.subtotal).toFixed(2)}</p>
          </div>
        ))}
      </div>

      <div className="confirmed-total">
        <span>{confirmed ? 'Total pagado' : 'Total'}</span>
        <span>${order.total.toFixed(2)}</span>
      </div>

      {timedOut && processing && (
        <p className="confirmed-note">
          Seguimos esperando la confirmación de Mercado Pago. Podés revisar el estado en Mis órdenes.
        </p>
      )}

      <div className="confirmed-actions">
        {canRetry && (
          <button className="confirmed-btn confirmed-retry-btn" onClick={onRetry} disabled={retrying}>
            {retrying ? 'Abriendo...' : (rejected ? 'Reintentar pago' : 'Pagar ahora')}
          </button>
        )}
        <button className="confirmed-btn" onClick={onBackToCatalog}>Volver al catálogo</button>
      </div>
    </div>
  )
}
