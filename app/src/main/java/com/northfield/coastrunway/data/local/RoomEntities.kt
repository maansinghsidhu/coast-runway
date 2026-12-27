package com.northfield.coastrunway.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.northfield.coastrunway.domain.FireMode
import com.northfield.coastrunway.domain.SimulationInput
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "scenarios")
data class ScenarioEntity(
    @PrimaryKey val id: String,
    val name: String,
    val fireMode: String,
    val currentAge: Int,
    val targetRetirementAge: Int,
    val lifeExpectancyAge: Int,
    val currentPortfolio: Double,
    val monthlyContribution: Double,
    val expectedNominalReturnPct: Double,
    val volatilityStdDevPct: Double,
    val inflationPct: Double,
    val expenseRatioPct: Double,
    val taxDragPct: Double,
    val annualRetirementSpending: Double,
    val safeWithdrawalRatePct: Double,
    val baristaMonthlyIncome: Double,
    val baristaYearsAfterCoast: Int,
    val guardrailsEnabled: Boolean,
    val guardrailBandPct: Double,
    val guardrailStepPct: Double,
    val crashAge: Int,
    val crashDepthPct: Double,
    val crashRecoveryYears: Int,
    val pensionStartAge: Int,
    val pensionMonthlyBenefit: Double,
    val dividendYieldPct: Double,
    val equitiesPct: Double,
    val bondsPct: Double,
    val cashPct: Double,
    val windfallAge: Int,
    val windfallAmount: Double,
    val seed: Long,
    val updatedAtEpochMs: Long,
) {
    fun toDomain(): SimulationInput = SimulationInput(
        id = id,
        name = name,
        fireMode = runCatching { FireMode.valueOf(fireMode) }.getOrDefault(FireMode.COAST),
        currentAge = currentAge,
        targetRetirementAge = targetRetirementAge,
        lifeExpectancyAge = lifeExpectancyAge,
        currentPortfolio = currentPortfolio,
        monthlyContribution = monthlyContribution,
        expectedNominalReturnPct = expectedNominalReturnPct,
        volatilityStdDevPct = volatilityStdDevPct,
        inflationPct = inflationPct,
        expenseRatioPct = expenseRatioPct,
        taxDragPct = taxDragPct,
        annualRetirementSpending = annualRetirementSpending,
        safeWithdrawalRatePct = safeWithdrawalRatePct,
        baristaMonthlyIncome = baristaMonthlyIncome,
        baristaYearsAfterCoast = baristaYearsAfterCoast,
        guardrailsEnabled = guardrailsEnabled,
        guardrailBandPct = guardrailBandPct,
        guardrailStepPct = guardrailStepPct,
        crashAge = crashAge,
        crashDepthPct = crashDepthPct,
        crashRecoveryYears = crashRecoveryYears,
        pensionStartAge = pensionStartAge,
        pensionMonthlyBenefit = pensionMonthlyBenefit,
        dividendYieldPct = dividendYieldPct,
        equitiesPct = equitiesPct,
        bondsPct = bondsPct,
        cashPct = cashPct,
        windfallAge = windfallAge,
        windfallAmount = windfallAmount,
        seed = seed,
    )

    companion object {
        fun fromDomain(input: SimulationInput, updatedAtEpochMs: Long): ScenarioEntity = ScenarioEntity(
            id = input.id,
            name = input.name,
            fireMode = input.fireMode.name,
            currentAge = input.currentAge,
            targetRetirementAge = input.targetRetirementAge,
            lifeExpectancyAge = input.lifeExpectancyAge,
            currentPortfolio = input.currentPortfolio,
            monthlyContribution = input.monthlyContribution,
            expectedNominalReturnPct = input.expectedNominalReturnPct,
            volatilityStdDevPct = input.volatilityStdDevPct,
            inflationPct = input.inflationPct,
            expenseRatioPct = input.expenseRatioPct,
            taxDragPct = input.taxDragPct,
            annualRetirementSpending = input.annualRetirementSpending,
            safeWithdrawalRatePct = input.safeWithdrawalRatePct,
            baristaMonthlyIncome = input.baristaMonthlyIncome,
            baristaYearsAfterCoast = input.baristaYearsAfterCoast,
            guardrailsEnabled = input.guardrailsEnabled,
            guardrailBandPct = input.guardrailBandPct,
            guardrailStepPct = input.guardrailStepPct,
            crashAge = input.crashAge,
            crashDepthPct = input.crashDepthPct,
            crashRecoveryYears = input.crashRecoveryYears,
            pensionStartAge = input.pensionStartAge,
            pensionMonthlyBenefit = input.pensionMonthlyBenefit,
            dividendYieldPct = input.dividendYieldPct,
            equitiesPct = input.equitiesPct,
            bondsPct = input.bondsPct,
            cashPct = input.cashPct,
            windfallAge = input.windfallAge,
            windfallAmount = input.windfallAmount,
            seed = input.seed,
            updatedAtEpochMs = updatedAtEpochMs,
        )
    }
}

@Entity(tableName = "portfolio_snapshots")
data class PortfolioSnapshotEntity(
    @PrimaryKey val id: String,
    val sourceLabel: String,
    val totalValue: Double,
    val equitiesPct: Double,
    val bondsPct: Double,
    val cashPct: Double,
    val weightedExpenseRatioPct: Double,
    val dividendYieldPct: Double,
    val holdingsSummaryJson: String,
    val createdAtEpochMs: Long,
)

@Dao
interface ScenarioDao {
    @Query("SELECT * FROM scenarios ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<ScenarioEntity>>

    @Query("SELECT * FROM scenarios ORDER BY updatedAtEpochMs DESC")
    suspend fun getAll(): List<ScenarioEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScenarioEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ScenarioEntity>)

    @Query("DELETE FROM scenarios WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM scenarios")
    suspend fun count(): Int
}

@Dao
interface PortfolioSnapshotDao {
    @Query("SELECT * FROM portfolio_snapshots ORDER BY createdAtEpochMs DESC LIMIT 20")
    fun observeRecent(): Flow<List<PortfolioSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: PortfolioSnapshotEntity)
}

@Database(
    entities = [ScenarioEntity::class, PortfolioSnapshotEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class CoastRunwayDatabase : RoomDatabase() {
    abstract fun scenarioDao(): ScenarioDao

    abstract fun portfolioSnapshotDao(): PortfolioSnapshotDao

    companion object {
        @Volatile
        private var instance: CoastRunwayDatabase? = null

        fun getInstance(context: Context): CoastRunwayDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                CoastRunwayDatabase::class.java,
                "coast_runway.db",
            ).build().also { instance = it }
        }
    }
}
