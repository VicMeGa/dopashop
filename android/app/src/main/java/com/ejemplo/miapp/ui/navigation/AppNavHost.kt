package com.ejemplo.miapp.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.ejemplo.miapp.data.model.Session
import com.ejemplo.miapp.ui.addresses.AddressesScreen
import com.ejemplo.miapp.ui.addresses.AddressesViewModel
import com.ejemplo.miapp.ui.auth.AuthMode
import com.ejemplo.miapp.ui.auth.AuthScreen
import com.ejemplo.miapp.ui.auth.AuthViewModel
import com.ejemplo.miapp.ui.cart.CartScreen
import com.ejemplo.miapp.ui.cart.CartViewModel
import com.ejemplo.miapp.ui.catalog.CatalogScreen
import com.ejemplo.miapp.ui.catalog.CatalogViewModel
import com.ejemplo.miapp.ui.checkout.CheckoutScreen
import com.ejemplo.miapp.ui.checkout.CheckoutViewModel
import com.ejemplo.miapp.ui.mystore.MyStoreScreen
import com.ejemplo.miapp.ui.mystore.MyStoreViewModel
import com.ejemplo.miapp.ui.orders.OrderConfirmedScreen
import com.ejemplo.miapp.ui.orders.OrderDetailScreen
import com.ejemplo.miapp.ui.orders.OrderDetailViewModel
import com.ejemplo.miapp.ui.orders.OrdersScreen
import com.ejemplo.miapp.ui.orders.OrdersViewModel
import com.ejemplo.miapp.ui.payments.PaymentMethodsScreen
import com.ejemplo.miapp.ui.payments.PaymentMethodsViewModel
import com.ejemplo.miapp.ui.payments.PaymentWebViewResult
import com.ejemplo.miapp.ui.payments.PaymentWebViewScreen
import com.ejemplo.miapp.ui.product.ProductDetailScreen
import com.ejemplo.miapp.ui.product.ProductDetailViewModel
import com.ejemplo.miapp.ui.storeprofile.StoreProfileScreen
import com.ejemplo.miapp.ui.storeprofile.StoreProfileViewModel

@Composable
fun AppNavHost(
    navController: NavHostController,
    catalogViewModel: CatalogViewModel,
    productDetailViewModel: ProductDetailViewModel,
    authViewModel: AuthViewModel,
    cartViewModel: CartViewModel,
    addressesViewModel: AddressesViewModel,
    paymentMethodsViewModel: PaymentMethodsViewModel
) {
    val session by authViewModel.session.collectAsStateWithLifecycle()

    val requireLogin: (String) -> Unit = { redirect ->
        authViewModel.setRedirect(redirect)
        navController.navigate("login") {
            popUpTo(navController.currentDestination?.id ?: navController.graph.startDestinationId) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = "catalog"
    ) {
        composable("catalog") {
            CatalogScreen(
                viewModel = catalogViewModel,
                onProductClick = { productId ->
                    navController.navigate("product/$productId")
                },
                onStoreClick = { storeId ->
                    navController.navigate("stores/$storeId")
                },
                onAddToCart = cartViewModel::add
            )
        }

        composable(
            route = "product/{productId}",
            arguments = listOf(navArgument("productId") { type = NavType.LongType })
        ) { entry ->
            val productId = entry.arguments?.getLong("productId") ?: return@composable
            LaunchedEffect(productId) {
                productDetailViewModel.loadProduct(productId)
            }
            ProductDetailScreen(
                viewModel = productDetailViewModel,
                onBackClick = { navController.popBackStack() },
                onStoreClick = { storeId ->
                    navController.navigate("stores/$storeId")
                },
                onAddToCart = cartViewModel::add,
                isAuthenticated = session != null,
                onLoginClick = { requireLogin("product/$productId") }
            )
        }

        composable("cart") {
            CartScreen(
                viewModel = cartViewModel,
                onContinueShopping = {
                    navController.navigate("catalog") { launchSingleTop = true }
                },
                onCheckout = { navController.navigate("checkout") }
            )
        }

        composable("checkout") {
            RequireAuth(
                session = session,
                redirect = "checkout",
                onRequireAuth = requireLogin
            ) {
                val viewModel: CheckoutViewModel = viewModel()
                CheckoutScreen(
                    viewModel = viewModel,
                    cartViewModel = cartViewModel,
                    onBackToCart = {
                        if (!navController.popBackStack("cart", inclusive = false)) {
                            navController.navigate("cart") { launchSingleTop = true }
                        }
                    },
                    onManageAddresses = { navController.navigate("addresses") },
                    onManagePayments = { navController.navigate("payment-methods") },
                    onOpenPayment = { url, orderId ->
                        navController.navigate(paymentRoute(url, "order", orderId))
                    }
                )
            }
        }

        composable("orders") {
            RequireAuth(
                session = session,
                redirect = "orders",
                onRequireAuth = requireLogin
            ) {
                val viewModel: OrdersViewModel = viewModel()
                OrdersScreen(
                    viewModel = viewModel,
                    onOrderClick = { orderId ->
                        navController.navigate("orders/$orderId")
                    },
                    onGoToCatalog = {
                        if (!navController.popBackStack("catalog", inclusive = false)) {
                            navController.navigate("catalog") { launchSingleTop = true }
                        }
                    }
                )
            }
        }

        composable(
            route = "orders/{orderId}",
            arguments = listOf(navArgument("orderId") { type = NavType.LongType })
        ) { entry ->
            val orderId = entry.arguments?.getLong("orderId") ?: return@composable
            RequireAuth(
                session = session,
                redirect = "orders/$orderId",
                onRequireAuth = requireLogin
            ) {
                val viewModel: OrderDetailViewModel = viewModel()
                OrderDetailScreen(
                    viewModel = viewModel,
                    orderId = orderId,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(
            route = "order-confirmed/{orderId}",
            arguments = listOf(navArgument("orderId") { type = NavType.LongType })
        ) { entry ->
            val orderId = entry.arguments?.getLong("orderId") ?: return@composable
            RequireAuth(
                session = session,
                redirect = "order-confirmed/$orderId",
                onRequireAuth = requireLogin
            ) {
                val viewModel: OrderDetailViewModel = viewModel()
                OrderConfirmedScreen(
                    viewModel = viewModel,
                    orderId = orderId,
                    onOpenPayment = { url ->
                        navController.navigate(paymentRoute(url, "order", orderId))
                    },
                    onBackToCatalog = {
                        if (!navController.popBackStack("catalog", inclusive = false)) {
                            navController.navigate("catalog") { launchSingleTop = true }
                        }
                    }
                )
            }
        }

        composable("addresses") {
            RequireAuth(
                session = session,
                redirect = "addresses",
                onRequireAuth = requireLogin
            ) {
                AddressesScreen(viewModel = addressesViewModel)
            }
        }

        composable("payment-methods") {
            RequireAuth(
                session = session,
                redirect = "payment-methods",
                onRequireAuth = requireLogin
            ) {
                PaymentMethodsScreen(
                    viewModel = paymentMethodsViewModel,
                    onOpenPayment = { url ->
                        navController.navigate(paymentRoute(url, "cards", -1L))
                    }
                )
            }
        }

        composable(
            route = "payment-webview?url={url}&mode={mode}&orderId={orderId}",
            arguments = listOf(
                navArgument("url") { type = NavType.StringType },
                navArgument("mode") {
                    type = NavType.StringType
                    defaultValue = "order"
                },
                navArgument("orderId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { entry ->
            val url = entry.arguments?.getString("url").orEmpty()
            val mode = entry.arguments?.getString("mode") ?: "order"
            val orderId = entry.arguments?.getLong("orderId") ?: -1L
            PaymentWebViewScreen(
                url = url,
                fallbackOrderId = orderId,
                onBack = { navController.popBackStack() },
                onResult = { result ->
                    when (result) {
                        is PaymentWebViewResult.Order -> {
                            cartViewModel.refresh()
                            navController.navigate("order-confirmed/${result.orderId}") {
                                popUpTo("catalog") { inclusive = false }
                                launchSingleTop = true
                            }
                        }

                        PaymentWebViewResult.Cards -> {
                            paymentMethodsViewModel.load()
                            if (!navController.popBackStack()) {
                                navController.navigate("payment-methods") {
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                }
            )
        }

        composable("my-store") {
            RequireAuth(
                session = session,
                redirect = "my-store",
                onRequireAuth = requireLogin
            ) {
                val viewModel: MyStoreViewModel = viewModel(
                    factory = MyStoreViewModel.Factory
                )
                MyStoreScreen(viewModel = viewModel)
            }
        }

        composable(
            route = "stores/{storeId}",
            arguments = listOf(navArgument("storeId") { type = NavType.LongType })
        ) { entry ->
            val storeId = entry.arguments?.getLong("storeId") ?: return@composable
            val viewModel: StoreProfileViewModel = viewModel(
                factory = StoreProfileViewModel.Factory
            )
            LaunchedEffect(storeId) {
                viewModel.load(storeId)
            }
            StoreProfileScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onProductClick = { productId ->
                    navController.navigate("product/$productId")
                },
                onAddToCart = cartViewModel::add
            )
        }

        composable("login") {
            AuthScreen(
                viewModel = authViewModel,
                mode = AuthMode.Login,
                onBack = {
                    authViewModel.clearRedirect()
                    navController.popBackStack()
                },
                onSuccess = {
                    navigateAfterAuth(navController, authViewModel.consumeRedirect())
                },
                onSwitchMode = {
                    navController.navigate("register") {
                        popUpTo("login") { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable("register") {
            AuthScreen(
                viewModel = authViewModel,
                mode = AuthMode.Register,
                onBack = {
                    authViewModel.clearRedirect()
                    navController.popBackStack()
                },
                onSuccess = {
                    navigateAfterAuth(navController, authViewModel.consumeRedirect())
                },
                onSwitchMode = {
                    navController.navigate("login") {
                        popUpTo("register") { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}

@Composable
private fun RequireAuth(
    session: Session?,
    redirect: String,
    onRequireAuth: (String) -> Unit,
    content: @Composable () -> Unit
) {
    if (session == null) {
        LaunchedEffect(redirect) {
            onRequireAuth(redirect)
        }
    } else {
        content()
    }
}

private fun paymentRoute(url: String, mode: String, orderId: Long): String {
    return "payment-webview?url=${Uri.encode(url, "")}&mode=$mode&orderId=$orderId"
}

private fun navigateAfterAuth(navController: NavHostController, target: String?) {
    when {
        target == null -> navController.popBackStack()
        target == "catalog" -> {
            if (!navController.popBackStack("catalog", inclusive = false)) {
                navController.navigate("catalog") {
                    popUpTo("login") { inclusive = true }
                }
            }
        }
        else -> navController.navigate(target) {
            popUpTo("login") { inclusive = true }
            launchSingleTop = true
        }
    }
}
