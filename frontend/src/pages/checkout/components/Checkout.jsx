import { useState, useEffect } from 'react'
import { Link } from 'react-router-dom'
import * as addressesApi from '../../../api/addresses.api'
import * as ordersApi from '../../../api/orders.api'

export default function Checkout({ cart, onBackToCart }) {
  const [addresses, setAddresses] = useState([])
  const [selectedAddressId, setSelectedAddressId] = useState(null)
  const [loadingData, setLoadingData] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [createdOrderId, setCreatedOrderId] = useState(null)

  useEffect(() => {
    async function load() {
      try {
        const addrs = await addressesApi.getAddresses()
        setAddresses(addrs)
        const defaultAddr = addrs.find(a => a.isDefault)
        if (defaultAddr) setSelectedAddressId(defaultAddr.id)
        else if (addrs.length > 0) setSelectedAddressId(addrs[0].id)
      } catch (e) {
        setError(e.message)
      } finally {
        setLoadingData(false)
      }
    }
    load()
  }, [])

  const subtotalOf = (item) => item.subtotal ?? item.product.price * item.quantity
  const itemsCount = cart.reduce((sum, item) => sum + item.quantity, 0)
  const total = cart.reduce((sum, item) => sum + subtotalOf(item), 0)
  const hasUnavailable = cart.some(item => item.available === false)

  if (cart.length === 0) {
    return (
      <div className="checkout-empty">
        <p>Tu carrito está vacío</p>
        <button className="checkout-back-btn" onClick={onBackToCart}>Volver a la tienda</button>
      </div>
    )
  }

  if (loadingData) {
    return <div className="store-loading">Cargando datos de envío...</div>
  }

  if (addresses.length === 0) {
    return (
      <div className="checkout-empty">
        <p>Necesitás una dirección de envío para continuar.</p>
        <Link to="/addresses" className="checkout-confirm-btn" style={{ textDecoration: 'none', display: 'inline-block', marginTop: 16 }}>
          Agregar dirección
        </Link>
      </div>
    )
  }

  async function handleConfirm() {
    if (hasUnavailable || submitting) {
      if (hasUnavailable) {
        setError('Hay productos sin stock suficiente. Modificá el carrito para continuar.')
      }
      return
    }
    setError('')
    setSubmitting(true)
    try {
      let orderId = createdOrderId
      if (!orderId) {
        const items = cart.map(item => ({
          productId: item.product.id,
          quantity: item.quantity,
        }))
        const order = await ordersApi.createOrder({
          addressId: selectedAddressId,
          items,
        })
        orderId = order.id
        setCreatedOrderId(orderId)
      }
      const session = await ordersApi.createPaymentSession(
        orderId,
        `${window.location.origin}/order-confirmed/${orderId}`
      )
      window.location.assign(session.paymentUrl)
    } catch (e) {
      setError(e.message)
      setSubmitting(false)
    }
  }

  return (
    <div className="checkout">
      <h2 className="checkout-title">Checkout</h2>

      {error && <p className="auth-error">{error}</p>}

      {createdOrderId && (
        <p className="checkout-option-detail">
          Orden #{createdOrderId} creada. Reintentá el pago para continuar.
        </p>
      )}

      <div className="checkout-section">
        <h3>Dirección de envío</h3>
        <div className="checkout-options">
          {addresses.map(addr => (
            <label key={addr.id} className={`checkout-option ${selectedAddressId === addr.id ? 'selected' : ''}`}>
              <input
                type="radio"
                name="address"
                checked={selectedAddressId === addr.id}
                disabled={!!createdOrderId}
                onChange={() => setSelectedAddressId(addr.id)}
              />
              <div>
                <p className="checkout-option-label">{addr.street}</p>
                <p className="checkout-option-detail">{addr.city}, {addr.state} {addr.zipCode}</p>
                {addr.isDefault && <span className="badge">Predeterminada</span>}
              </div>
            </label>
          ))}
        </div>
        <Link to="/addresses" className="header-link">Gestionar direcciones</Link>
      </div>

      <div className="checkout-section">
        <h3>Método de pago</h3>
        <p className="checkout-option-detail">
          Al confirmar, se abre Mercado Pago para pagar con tarjeta nueva o guardada.
          Solo aceptamos tarjetas de crédito o débito.
        </p>
        <Link to="/payment-methods" className="header-link">Gestionar tarjetas</Link>
      </div>

      <div className="checkout-section">
        <h3>Resumen</h3>
        <div className="checkout-items">
          {cart.map(item => (
            <div key={item.product.id} className="checkout-item">
              <img className="checkout-item-img" src={item.product.images?.[0] || ''} alt={item.product.title} />
              <div className="checkout-item-info">
                <p className="checkout-item-title">{item.product.title}</p>
                <p className="checkout-item-unit">${item.product.price} × {item.quantity}</p>
                {item.available === false && (
                  <p className="checkout-item-unit" style={{ color: '#e74c3c' }}>Sin stock suficiente</p>
                )}
              </div>
              <p className="checkout-item-subtotal">${subtotalOf(item).toFixed(2)}</p>
            </div>
          ))}
        </div>
        <div className="checkout-summary">
          <div className="checkout-summary-row">
            <span>Artículos</span>
            <span>{itemsCount}</span>
          </div>
          <div className="checkout-summary-row total">
            <span>Total</span>
            <span>${total.toFixed(2)}</span>
          </div>
        </div>
      </div>

      {hasUnavailable && (
        <div className="payment-rejected">
          <p>Hay productos sin stock suficiente. Modificá el carrito para continuar.</p>
        </div>
      )}

      <div className="checkout-actions">
        <button className="checkout-back-btn" onClick={onBackToCart} disabled={submitting}>
          Regresar al carrito
        </button>
        <button className="checkout-confirm-btn" onClick={handleConfirm} disabled={submitting || hasUnavailable}>
          {submitting ? 'Procesando...' : (createdOrderId ? 'Reintentar pago' : 'Confirmar compra')}
        </button>
      </div>
    </div>
  )
}
