import { useParams } from 'react-router-dom'
import { useState, useEffect } from 'react'
import { getOrderById, createPaymentSession } from '../../api/orders.api'
import ConfirmedOrder from './components/ConfirmedOrder'

const TERMINAL_PAYMENT = ['APPROVED', 'REJECTED', 'REFUNDED', 'CANCELLED']
const ACTIVE_PAYMENT = ['PENDING', 'PROCESSING']
const MAX_ATTEMPTS = 15

export default function OrderConfirmedPage({ onBackToCatalog }) {
  const { orderId } = useParams()
  const [order, setOrder] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [timedOut, setTimedOut] = useState(false)
  const [retrying, setRetrying] = useState(false)

  useEffect(() => {
    let cancelled = false
    let timer = null
    let attempts = 0

    async function tick() {
      try {
        const data = await getOrderById(orderId)
        if (cancelled) return
        setOrder(data)
        setError('')
        setLoading(false)

        const needsPolling = data.status === 'PENDING'
          && ACTIVE_PAYMENT.includes(data.latestPaymentStatus)
          && attempts < MAX_ATTEMPTS
        if (needsPolling) {
          attempts += 1
          timer = setTimeout(tick, 4000)
        } else if (
          data.status === 'PENDING'
          && ACTIVE_PAYMENT.includes(data.latestPaymentStatus)
          && attempts >= MAX_ATTEMPTS
        ) {
          setTimedOut(true)
        }
      } catch (e) {
        if (!cancelled) {
          setError(e.message)
          setLoading(false)
        }
      }
    }

    tick()
    return () => {
      cancelled = true
      if (timer) clearTimeout(timer)
    }
  }, [orderId])

  async function handleRetry() {
    if (!order || retrying) return
    setRetrying(true)
    setError('')
    try {
      const session = await createPaymentSession(
        order.id,
        `${window.location.origin}/order-confirmed/${order.id}`
      )
      window.location.assign(session.paymentUrl)
    } catch (e) {
      setError(e.message)
      setRetrying(false)
    }
  }

  if (loading) return <div className="store-loading">Cargando orden...</div>
  if (error && !order) return <div className="store-loading" style={{ color: '#e74c3c' }}>{error}</div>
  if (!order) return null

  const paymentStatus = order.latestPaymentStatus
  const canRetry = order.status === 'PENDING'
    && (timedOut || !ACTIVE_PAYMENT.includes(paymentStatus)) 
    && !TERMINAL_PAYMENT.includes(paymentStatus)

  return (
    <div className="store-body">
      <main className="store-main">
        {error && <p className="auth-error">{error}</p>}
        <ConfirmedOrder
          order={order}
          onBackToCatalog={onBackToCatalog}
          canRetry={canRetry}
          onRetry={handleRetry}
          retrying={retrying}
          timedOut={timedOut}
        />
      </main>
    </div>
  )
}
