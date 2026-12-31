package com.xemophon.aljabr.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowRightAlt
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DataArray
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.JoinInner
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Transform
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.R
import com.xemophon.aljabr.modules.algebra.matrices.MatrixScreen
import com.xemophon.aljabr.modules.algebra.matrices.MatrixViewModel
import com.xemophon.aljabr.modules.algebra.polynomials.PolyCalc
import com.xemophon.aljabr.modules.basic.BasicCalc
import com.xemophon.aljabr.modules.calculus.differentiate.DiffCalc
import com.xemophon.aljabr.modules.graphMaker.GraphMaker
import com.xemophon.aljabr.modules.calculus.integrate.standard.IntegCalc
import com.xemophon.aljabr.modules.calculus.integrate.geometric.GeoIntegCalc
import com.xemophon.aljabr.modules.calculus.laplace.LaplaceCalc
import com.xemophon.aljabr.modules.calculus.limits.Limits
import com.xemophon.aljabr.modules.algebra.bde.BDECalc
import com.xemophon.aljabr.modules.conversions.ConvertorPage
import com.xemophon.aljabr.modules.conversions.UtilitiesScreen
import com.xemophon.aljabr.modules.misc.MiscPage
import com.xemophon.aljabr.modules.series.fourier.FourierCalc
import com.xemophon.aljabr.modules.series.taylor.TaylorCalc
import com.xemophon.aljabr.modules.statistics.hypothesis.HypothesisCalc
import com.xemophon.aljabr.modules.statistics.descriptives.DescriptivesScreen
import com.xemophon.aljabr.modules.statistics.distributions.DistCalc
import com.xemophon.aljabr.modules.statistics.probability.ProbabilityCalc
import kotlinx.serialization.Serializable

@Serializable
object BasicCalcRoute
@Serializable
object GraphMakerRoute
@Serializable
object LimitsRoute
@Serializable
object IntegrateRoute
@Serializable
object IntegrateTwoDRoute
@Serializable
object DifferentiateRoute
@Serializable
object MiscRoute
@Serializable
object ConvertorRoute
@Serializable
object SheetRoute
@Serializable
object PolyRoute
@Serializable
object MatrixRoute
@Serializable
object FourierRoute
@Serializable
object TaylorRoute
@Serializable
object LaplaceRoute
@Serializable
object OdeRoute
@Serializable
object DescriptivesRoute
@Serializable
object DistributionsRoute
@Serializable
object ConfidenceRoute
@Serializable
object ProbabilityRoute

val Calculus = listOf(
    CalculatorVariant(
        route = LimitsRoute,
        routeClass = LimitsRoute::class,
        label = "Limits",
        icon = Icons.AutoMirrored.Filled.ArrowRightAlt,
        content = { onOpenDrawer -> Limits(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = IntegrateRoute,
        routeClass = IntegrateRoute::class,
        label = "Standard Integration",
        icon = Icons.Default.Functions,
        content = { onOpenDrawer -> IntegCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = IntegrateTwoDRoute,
        routeClass = IntegrateTwoDRoute::class,
        label = "Line & Complex Integrals",
        icon = R.drawable.twodimens,
        content = { onOpenDrawer -> GeoIntegCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = DifferentiateRoute,
        routeClass = DifferentiateRoute::class,
        label = "Differentiate",
        icon = R.drawable.function,
        content = { onOpenDrawer -> DiffCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = LaplaceRoute,
        routeClass = LaplaceRoute::class,
        label = "Laplace Transform",
        icon = Icons.Default.Transform,
        content = { onOpenDrawer -> LaplaceCalc(onOpenDrawer = onOpenDrawer) }
    )
)

val Algebra = listOf(
    CalculatorVariant(
        route = PolyRoute,
        routeClass = PolyRoute::class,
        label = "Polynomials",
        icon = Icons.Default.JoinInner,
        content = { onOpenDrawer -> PolyCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = MatrixRoute,
        routeClass = MatrixRoute::class,
        label = "Matrices",
        icon = Icons.Default.DataArray,
        content = { onOpenDrawer ->
            val viewModel: MatrixViewModel = viewModel()
            MatrixScreen(
                viewModel = viewModel,
                onOpenDrawer = onOpenDrawer
            )
        }
    ),
    CalculatorVariant(
        route = OdeRoute,
        routeClass = OdeRoute::class,
        label = "Differential Equations",
        icon = R.drawable.primes,
        content = { onOpenDrawer -> BDECalc(onOpenDrawer = onOpenDrawer) }
    )
)

val Series = listOf(
    CalculatorVariant(
        route = FourierRoute,
        routeClass = FourierRoute::class,
        label = "Fourier Series",
        icon = R.drawable.fourier,
        content = { onOpenDrawer -> FourierCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = TaylorRoute,
        routeClass = TaylorRoute::class,
        label = "Taylor Series",
        icon = R.drawable.taylor,
        content = { onOpenDrawer -> TaylorCalc(onOpenDrawer = onOpenDrawer) }
    )
)

val Misc = listOf(
    CalculatorVariant(
        route = BasicCalcRoute,
        routeClass = BasicCalcRoute::class,
        label = "Basic Calculator",
        icon = Icons.Default.Calculate,
        content = { onOpenDrawer -> BasicCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = GraphMakerRoute,
        routeClass = GraphMakerRoute::class,
        label = "Graph Maker",
        icon = Icons.AutoMirrored.Filled.ShowChart,
        content = { onOpenDrawer -> GraphMaker(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = MiscRoute,
        routeClass = MiscRoute::class,
        label = "Settings & About",
        icon = Icons.Default.Settings,
        content = { onOpenDrawer -> MiscPage(onOpenDrawer = onOpenDrawer) }
    )
)

val ReferenceSheets = listOf(
    CalculatorVariant(
        route = ConvertorRoute,
        routeClass = ConvertorRoute::class,
        label = "Convertors",
        icon = Icons.Default.Repeat,
        content = { onOpenDrawer -> ConvertorPage(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = SheetRoute,
        routeClass = SheetRoute::class,
        label = "Reference Sheets",
        icon = Icons.AutoMirrored.Filled.Article,
        content = { onOpenDrawer -> UtilitiesScreen(onOpenDrawer = onOpenDrawer)}
    )
)

val Statistics = listOf(
    CalculatorVariant(
        route = ProbabilityRoute,
        routeClass = ProbabilityRoute::class,
        label = "Probability & DRV",
        icon = R.drawable.distributions,
        content = { onOpenDrawer -> ProbabilityCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = DescriptivesRoute,
        routeClass = DescriptivesRoute::class,
        label = "Descriptive Statistics",
        icon = R.drawable.analysis,
        content = { onOpenDrawer -> DescriptivesScreen(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = DistributionsRoute,
        routeClass = DistributionsRoute::class,
        label = "Distributions",
        icon = R.drawable.distributions,
        content = { onOpenDrawer -> DistCalc(onOpenDrawer = onOpenDrawer) }
    ),
    CalculatorVariant(
        route = ConfidenceRoute,
        routeClass = ConfidenceRoute::class,
        label = "Confidence Intervals",
        icon = R.drawable.hypothesis,
        content = { onOpenDrawer -> HypothesisCalc(onOpenDrawer = onOpenDrawer) }
    )
)