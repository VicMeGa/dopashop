(() => {
  const token = new URLSearchParams(window.location.search).get('token');
  const loading = document.getElementById('loading');
  const errorBox = document.getElementById('error');
  const paymentSection = document.getElementById('payment-section');
  const cardsSection = document.getElementById('cards-section');
  const resultSection = document.getElementById('result');
  const amount = document.getElementById('amount');
  const back = document.getElementById('back');

  function showError(message) {
    loading.hidden = true;
    errorBox.textContent = message;
    errorBox.hidden = false;
  }

  function showResult(title, message, returnUrl, redirect) {
    resultSection.hidden = false;
    document.getElementById('result-title').textContent = title;
    document.getElementById('result-message').textContent = message;
    if (returnUrl) {
      back.href = returnUrl;
      back.hidden = false;
    }
    if (redirect && returnUrl) {
      setTimeout(() => { window.location.href = returnUrl; }, 1500);
    }
  }

  if (!token) {
    showError('Falta el token de la sesión de pago.');
    return;
  }

  const sessionBase = '/api/payments/session/' + encodeURIComponent(token);

  fetch(sessionBase)
    .then(async (res) => {
      const body = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(body.message || 'No se pudo cargar la sesión de pago');
      return body;
    })
    .then((data) => {
      loading.hidden = true;
      if (data.returnUrl) {
        const cancel = document.getElementById('cancel-link');
        cancel.href = data.returnUrl;
        cancel.hidden = false;
      }
      if (!data.publicKey) {
        throw new Error('Mercado Pago no está configurado (falta la public key).');
      }
      const mp = new window.MercadoPago(data.publicKey, { locale: data.locale || 'es-MX' });
      if (data.purpose === 'CARD_SETUP') {
        setupCards(mp, data);
      } else {
        setupPayment(mp, data);
      }
    })
    .catch((err) => showError(err.message || 'Error al cargar la página de pago'));

  function setupPayment(mp, data) {
    paymentSection.hidden = false;
    amount.textContent = new Intl.NumberFormat('es-MX', {
      style: 'currency',
      currency: data.currency || 'MXN'
    }).format(Number(data.total || 0));

    const initialization = { amount: Number(data.total || 0) };
    const payer = {};
    if (data.customerId) payer.customerId = data.customerId;
    if (data.cards && data.cards.length) payer.cardsIds = data.cards.map((c) => c.mpCardId);
    if (Object.keys(payer).length > 0) initialization.payer = payer;

    const settings = {
      initialization,
      customization: {
        paymentMethods: {
          creditCard: 'all',
          debitCard: 'all'
        }
      },
      callbacks: {
        onReady: () => { loading.hidden = true; },
        onError: (err) => { showError((err && err.message) || 'Error en el formulario de pago'); },
        onSubmit: async (formData, additionalData) => {
          const card = (formData && formData.formData) || formData || {};
          const paymentType = (formData && (formData.paymentType || formData.selectedPaymentMethod)) || '';
          const typeMap = {
            creditCard: 'credit_card',
            debitCard: 'debit_card',
            prepaidCard: 'prepaid_card',
            credit_card: 'credit_card',
            debit_card: 'debit_card',
            prepaid_card: 'prepaid_card'
          };
          const paymentTypeId = (additionalData && additionalData.paymentTypeId)
            || typeMap[paymentType]
            || paymentType;

          await processPayment(data, {
            token: card.token,
            paymentMethodId: card.payment_method_id,
            paymentTypeId,
            installments: card.installments || 1,
            payer: {
              email: card.payer && card.payer.email,
              identification: card.payer && card.payer.identification
            },
            idempotencyKey: newIdempotencyKey()
          });
        }
      }
    };

    mp.bricks().create('payment', 'payment-brick', settings)
      .catch((err) => showError((err && err.message) || 'No se pudo iniciar el formulario de pago'));
  }

  async function processPayment(data, payload) {
    const res = await fetch(sessionBase + '/pay', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });

    const result = await res.json().catch(() => ({}));
    if (!res.ok) {
      const message = result.message || 'No se pudo procesar el pago';
      showError(message);
      throw new Error(message);
    }

    if (result.status === 'APPROVED') {
      showResult('Pago aprobado', 'Tu pedido fue confirmado.', data.returnUrl, true);
    } else if (result.status === 'PENDING' || result.status === 'PROCESSING') {
      showResult('Pago en proceso', 'Estamos esperando la confirmación de Mercado Pago.', data.returnUrl, true);
    } else {
      showResult('Pago no completado', result.message || 'La tarjeta fue rechazada. Podés intentarlo de nuevo.', data.returnUrl, false);
      throw new Error(result.message || 'Pago rechazado');
    }
  }

  function newIdempotencyKey() {
    return (window.crypto && window.crypto.randomUUID)
      ? window.crypto.randomUUID()
      : String(Date.now()) + '-' + Math.random().toString(16).slice(2);
  }

  function setupCards(mp, data) {
    cardsSection.hidden = false;
    const fields = mp.fields;
    fields.create('cardNumber', { placeholder: 'Número de tarjeta' }).mount('cardNumber');
    fields.create('expirationDate', { placeholder: 'MM/AA' }).mount('expirationDate');
    fields.create('securityCode', { placeholder: 'CVV' }).mount('securityCode');

    const button = document.getElementById('save-card');
    const cardError = document.getElementById('card-error');

    button.addEventListener('click', async () => {
      button.disabled = true;
      cardError.hidden = true;
      try {
        const cardholderName = document.getElementById('cardholderName').value.trim();
        if (!cardholderName) throw new Error('Ingresá el nombre del titular.');

        const identificationNumber = document.getElementById('identificationNumber').value.trim();
        const tokenParams = { cardholderName };
        if (identificationNumber) {
          tokenParams.identificationType = 'RFC';
          tokenParams.identificationNumber = identificationNumber;
        }

        const cardToken = await fields.createCardToken(tokenParams);
        const alias = document.getElementById('alias').value.trim();

        const res = await fetch(sessionBase + '/cards', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ token: cardToken.id, alias })
        });
        const body = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(body.message || 'No se pudo guardar la tarjeta');

        showResult('Tarjeta guardada', 'La tarjeta quedó asociada a tu cuenta.', data.returnUrl, false);
        cardsSection.hidden = true;
      } catch (err) {
        cardError.textContent = err.message || 'No se pudo guardar la tarjeta';
        cardError.hidden = false;
      } finally {
        button.disabled = false;
      }
    });
  }
})();
