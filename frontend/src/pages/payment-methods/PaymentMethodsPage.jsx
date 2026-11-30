import { useState, useEffect } from 'react'
import { Link } from 'react-router-dom'
import * as pmApi from '../../api/paymentMethods.api'

export default function PaymentMethodsPage() {
  const [cards, setCards] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [adding, setAdding] = useState(false)
  const [deleting, setDeleting] = useState(null)

  async function load() {
    try {
      const data = await pmApi.getPaymentMethods()
      setCards(data.cards || [])
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { load() }, [])

  async function handleAdd() {
    setError('')
    setAdding(true)
    try {
      const session = await pmApi.createCardSession(`${window.location.origin}/payment-methods`)
      window.location.assign(session.paymentUrl)
    } catch (e) {
      setError(e.message)
      setAdding(false)
    }
  }

  async function handleDelete(id) {
    setDeleting(id)
    try {
      await pmApi.deletePaymentMethod(id)
      setCards(prev => prev.filter(card => card.id !== id))
    } catch (e) {
      setError(e.message)
    } finally {
      setDeleting(null)
    }
  }

  if (loading) return <div className="store-loading">Cargando métodos de pago...</div>

  return (
    <div className="store-body">
      <main className="store-main">
        <div className="page-header">
          <h2>Mis métodos de pago</h2>
          <button className="btn-primary" onClick={handleAdd} disabled={adding}>
            {adding ? 'Abriendo...' : 'Agregar tarjeta'}
          </button>
        </div>

        {error && <p className="auth-error">{error}</p>}

        <p className="checkout-option-detail">
          Las tarjetas se ingresan en Mercado Pago. Solo guardamos la marca y los últimos 4 dígitos.
        </p>

        <div className="payment-methods-list">
          {cards.length === 0 && (
            <p className="empty-state">No tenés tarjetas guardadas.</p>
          )}
          {cards.map(card => (
            <div key={card.id} className="payment-card">
              <div className="payment-card-info">
                <span className="payment-card-brand">{card.cardBrand}</span>
                <span className="payment-card-alias">{card.alias}</span>
                <span className="payment-card-last4">•••• {card.cardLastFour}</span>
              </div>
              <button className="btn-danger" onClick={() => handleDelete(card.id)} disabled={deleting === card.id}>
                {deleting === card.id ? '...' : 'Eliminar'}
              </button>
            </div>
          ))}
        </div>

        <Link to="/checkout" className="checkout-back-btn" style={{ display: 'inline-block', marginTop: 20, textAlign: 'center', textDecoration: 'none' }}>
          Volver al checkout
        </Link>
      </main>
    </div>
  )
}
