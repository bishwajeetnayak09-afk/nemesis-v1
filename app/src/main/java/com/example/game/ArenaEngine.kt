package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.model.AttackPatternType
import com.example.model.AttackPhaseBlueprint
import com.example.model.BossBlueprint
import com.example.model.MatchTelemetry
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class BossDashSubState {
    NONE,
    TELEGRAPH,
    DASHING
}

enum class OrbitalSubState {
    NONE,
    TELEGRAPH,
    ACTIVE
}

data class Afterimage(
    val x: Float,
    val y: Float,
    val angle: Float,
    var alpha: Float
)

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val isPlayerBolt: Boolean,
    val color: Color,
    val damage: Int,
    var life: Float
)

data class ShockwaveRing(
    val x: Float,
    val y: Float,
    var radius: Float,
    val maxRadius: Float,
    val expandSpeed: Float,
    val color: Color,
    var hasHitPlayer: Boolean = false
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    val color: Color,
    var life: Float,
    val maxLife: Float
)

data class HudSnapshot(
    val bossHp: Int,
    val bossMaxHp: Int,
    val currentPhase: Int,
    val phaseTitle: String,
    val playerHp: Int,
    val playerMaxHp: Int,
    val dashCooldownRemaining: Float,
    val dashCooldownTotal: Float,
    val phaseAlertBanner: String? = null
)

interface ArenaEventListener {
    fun onPlayerDash()
    fun onPlayerHit()
    fun onPhaseTransition(newPhase: Int, title: String)
    fun onMatchFinished(telemetry: MatchTelemetry)
}

class ArenaEngine(
    val blueprint: BossBlueprint,
    private val listener: ArenaEventListener
) {
    // Virtual arena bounds (scaled cleanly by min(width, height) / 1000f)
    var arenaWidth: Float = 1000f
        private set
    var arenaHeight: Float = 1750f
        private set
    var topSafeMargin: Float = 180f
        private set
    var bottomSafeMargin: Float = 190f
        private set

    private var initializedBounds = false
    var isFinished: Boolean = false
        private set

    // Player state
    var playerX = 500f
    var playerY = 1250f
    var playerVx = 0f
    var playerVy = 0f
    var playerAimAngle = -PI.toFloat() / 2f
    var playerHp = PLAYER_MAX_HP
    val playerRadius = 13f
    var dashTimer = 0f
    var dashCooldown = 0f
    var dashDirX = 0f
    var dashDirY = -1f
    var iFramesTimer = 0f
    var playerHitFlashTimer = 0f
    var fireCooldown = 0f
    val playerAfterimages = mutableListOf<Afterimage>()

    // Boss state
    var bossX = 500f
    var bossY = 440f
    var bossVx = 0f
    var bossVy = 0f
    var bossHp = blueprint.maxHp
    val bossMaxHp = blueprint.maxHp
    val bossRadius = 54f * blueprint.sizeMultiplier
    var bossCurrentPhase = 1
    var bossPhaseTitle = blueprint.attackPhases.firstOrNull()?.phaseTitle ?: "PHASE 1"
    var bossShieldAngle = 0f
    var bossPulsePhase = 0f
    var bossHitFlashTimer = 0f
    var bossPhaseBannerTimer = 0f

    // Pattern sequencer
    private var patternIndex = 0
    private var patternStateTimer = 0.8f
    private var activePattern: AttackPatternType? = null
    private var patternSubTimer = 0f
    private var patternDurationTimer = 0f
    private var spiralAngle = 0f
    private var burstVolleysRemaining = 0

    // Dash & shockwave state
    var dashSubState = BossDashSubState.NONE
    var dashTelegraphTimer = 0f
    var bossDashStartX = 0f
    var bossDashStartY = 0f
    var bossDashTargetX = 0f
    var bossDashTargetY = 0f
    var bossDashProgress = 0f

    // Orbital laser state
    var orbitalSubState = OrbitalSubState.NONE
    var orbitalTimer = 0f
    var orbitalAngle = 0f
    var orbitalBeamCount = 2
    val orbitalBeamLength = 540f

    // Screen shake & FX
    var screenShakeTrauma = 0f
    var shakeOffsetX = 0f
    var shakeOffsetY = 0f
    val projectiles = mutableListOf<Projectile>()
    val shockwaves = mutableListOf<ShockwaveRing>()
    val particles = mutableListOf<Particle>()

    // Input state
    var moveInputX = 0f
    var moveInputY = 0f
    var isFiring = false

    // Telemetry accumulators
    private var leftDashes = 0
    private var rightDashes = 0
    private var totalShotsFired = 0
    private var shotsHit = 0
    private var distanceSum = 0.0
    private var frameCount = 0
    private var damageTaken = 0
    private var matchTimeSeconds = 0f

    private val primaryColor = blueprint.primaryColor()
    private val secondaryColor = blueprint.secondaryColor()

    fun updateArenaBounds(widthUnits: Float, heightUnits: Float, topMarginUnits: Float, bottomMarginUnits: Float) {
        if (widthUnits <= 100f || heightUnits <= 100f) return
        arenaWidth = widthUnits
        arenaHeight = heightUnits
        topSafeMargin = topMarginUnits
        bottomSafeMargin = bottomMarginUnits

        if (!initializedBounds) {
            initializedBounds = true
            bossX = arenaWidth * 0.5f
            bossY = (topSafeMargin + (arenaHeight - topSafeMargin - bottomSafeMargin) * 0.25f)
            playerX = arenaWidth * 0.5f
            playerY = (topSafeMargin + (arenaHeight - topSafeMargin - bottomSafeMargin) * 0.78f)
        } else {
            playerX = playerX.coerceIn(36f, arenaWidth - 36f)
            playerY = playerY.coerceIn(topSafeMargin + 24f, arenaHeight - bottomSafeMargin - 24f)
            bossX = bossX.coerceIn(bossRadius + 24f, arenaWidth - bossRadius - 24f)
            bossY = bossY.coerceIn(topSafeMargin + bossRadius + 16f, arenaHeight - bottomSafeMargin - bossRadius - 16f)
        }
    }

    fun triggerDash() {
        if (isFinished || dashCooldown > 0f) return
        dashCooldown = DASH_COOLDOWN_SECONDS
        dashTimer = DASH_DURATION_SECONDS
        iFramesTimer = maxOf(iFramesTimer, DASH_IFRAMES_SECONDS)

        val mag = hypot(moveInputX, moveInputY)
        if (mag > 0.15f) {
            dashDirX = moveInputX / mag
            dashDirY = moveInputY / mag
        } else {
            // Strafe perpendicular to boss if thumbstick idle
            val toBossX = bossX - playerX
            val toBossY = bossY - playerY
            val dist = hypot(toBossX, toBossY).coerceAtLeast(1f)
            dashDirX = -toBossY / dist
            dashDirY = toBossX / dist
        }

        // Classify left vs right dash for adaptive Gemini telemetry
        if (dashDirX < -0.15f) {
            leftDashes++
        } else if (dashDirX > 0.15f) {
            rightDashes++
        } else {
            val toBossX = bossX - playerX
            val toBossY = bossY - playerY
            val cross = toBossX * dashDirY - toBossY * dashDirX
            if (cross < 0f) leftDashes++ else rightDashes++
        }

        spawnParticleBurst(
            x = playerX,
            y = playerY,
            count = 14,
            color = Color(0xFF00F0FF),
            speedMin = 120f,
            speedMax = 340f
        )
        listener.onPlayerDash()
    }

    fun step(dtRaw: Float) {
        if (isFinished) return
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        matchTimeSeconds += dt

        updateShake(dt)
        updatePlayer(dt)
        updateBoss(dt)
        updateProjectiles(dt)
        updateShockwaves(dt)
        updateOrbitalDamage(dt)
        updateParticles(dt)

        val distToBoss = hypot(bossX - playerX, bossY - playerY)
        distanceSum += distToBoss
        frameCount++

        if (bossHp <= 0) {
            bossHp = 0
            finishMatch(victory = true)
        } else if (playerHp <= 0) {
            playerHp = 0
            finishMatch(victory = false)
        }
    }

    fun buildHudSnapshot(): HudSnapshot {
        return HudSnapshot(
            bossHp = bossHp,
            bossMaxHp = bossMaxHp,
            currentPhase = bossCurrentPhase,
            phaseTitle = bossPhaseTitle,
            playerHp = playerHp,
            playerMaxHp = PLAYER_MAX_HP,
            dashCooldownRemaining = dashCooldown,
            dashCooldownTotal = DASH_COOLDOWN_SECONDS,
            phaseAlertBanner = if (bossPhaseBannerTimer > 0f) "PHASE 2: $bossPhaseTitle" else null
        )
    }

    private fun updateShake(dt: Float) {
        if (screenShakeTrauma > 0f) {
            screenShakeTrauma = (screenShakeTrauma - dt * 1.9f).coerceAtLeast(0f)
            val magnitude = screenShakeTrauma * screenShakeTrauma * 24f
            shakeOffsetX = (Random.nextFloat() * 2f - 1f) * magnitude
            shakeOffsetY = (Random.nextFloat() * 2f - 1f) * magnitude
        } else {
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    private fun updatePlayer(dt: Float) {
        dashCooldown = (dashCooldown - dt).coerceAtLeast(0f)
        iFramesTimer = (iFramesTimer - dt).coerceAtLeast(0f)
        playerHitFlashTimer = (playerHitFlashTimer - dt).coerceAtLeast(0f)
        fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)

        if (dashTimer > 0f) {
            dashTimer = (dashTimer - dt).coerceAtLeast(0f)
            playerVx = dashDirX * PLAYER_DASH_SPEED
            playerVy = dashDirY * PLAYER_DASH_SPEED
            playerAfterimages.add(Afterimage(playerX, playerY, playerAimAngle, 0.75f))
        } else {
            val mag = hypot(moveInputX, moveInputY)
            val clampedMag = mag.coerceAtMost(1f)
            if (mag > 0.05f) {
                playerVx = (moveInputX / mag) * PLAYER_MOVE_SPEED * clampedMag
                playerVy = (moveInputY / mag) * PLAYER_MOVE_SPEED * clampedMag
            } else {
                playerVx = 0f
                playerVy = 0f
            }
        }

        playerX = (playerX + playerVx * dt).coerceIn(32f, arenaWidth - 32f)
        playerY = (playerY + playerVy * dt).coerceIn(
            topSafeMargin + 22f,
            arenaHeight - bottomSafeMargin - 22f
        )

        playerAimAngle = atan2(bossY - playerY, bossX - playerX)

        // Update afterimages
        val iterator = playerAfterimages.iterator()
        while (iterator.hasNext()) {
            val img = iterator.next()
            img.alpha -= dt * 3.4f
            if (img.alpha <= 0f) iterator.remove()
        }

        // Fire rapid energy bolts toward boss
        if (isFiring && fireCooldown <= 0f) {
            fireCooldown = PLAYER_FIRE_INTERVAL
            totalShotsFired++
            val dx = bossX - playerX
            val dy = bossY - playerY
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val dirX = dx / dist
            val dirY = dy / dist
            val muzzleX = playerX + dirX * 22f
            val muzzleY = playerY + dirY * 22f

            projectiles.add(
                Projectile(
                    x = muzzleX,
                    y = muzzleY,
                    vx = dirX * PLAYER_BOLT_SPEED,
                    vy = dirY * PLAYER_BOLT_SPEED,
                    radius = 7.5f,
                    isPlayerBolt = true,
                    color = Color(0xFF00F0FF),
                    damage = PLAYER_BOLT_DAMAGE,
                    life = 2.2f
                )
            )
            spawnParticleBurst(
                x = muzzleX,
                y = muzzleY,
                count = 3,
                color = Color(0xFF80F8FF),
                speedMin = 60f,
                speedMax = 140f
            )
        }
    }

    private fun updateBoss(dt: Float) {
        bossHitFlashTimer = (bossHitFlashTimer - dt).coerceAtLeast(0f)
        bossPhaseBannerTimer = (bossPhaseBannerTimer - dt).coerceAtLeast(0f)
        bossPulsePhase += dt * (if (bossCurrentPhase == 2) 5.5f else 3.2f)
        bossShieldAngle += dt * (if (bossCurrentPhase == 2) -1.9f else 1.15f)

        val hpRatio = bossHp.toFloat() / bossMaxHp.toFloat()
        val phaseConfig = blueprint.phaseForHpRatio(hpRatio)
        if (phaseConfig.phaseNumber != bossCurrentPhase) {
            bossCurrentPhase = phaseConfig.phaseNumber
            bossPhaseTitle = phaseConfig.phaseTitle
            bossPhaseBannerTimer = 2.4f
            screenShakeTrauma = 0.85f
            spawnParticleBurst(bossX, bossY, 34, secondaryColor, 140f, 520f)
            listener.onPhaseTransition(bossCurrentPhase, bossPhaseTitle)
        }

        // Handle active sub-states first
        when (dashSubState) {
            BossDashSubState.TELEGRAPH -> {
                dashTelegraphTimer -= dt
                if (dashTelegraphTimer <= 0f) {
                    dashSubState = BossDashSubState.DASHING
                    bossDashStartX = bossX
                    bossDashStartY = bossY
                    bossDashProgress = 0f
                }
                return
            }
            BossDashSubState.DASHING -> {
                bossDashProgress += dt / 0.34f
                val t = bossDashProgress.coerceIn(0f, 1f)
                val eased = t * (2f - t)
                bossX = bossDashStartX + (bossDashTargetX - bossDashStartX) * eased
                bossY = bossDashStartY + (bossDashTargetY - bossDashStartY) * eased

                // Contact check during dash
                if (iFramesTimer <= 0f && hypot(playerX - bossX, playerY - bossY) < bossRadius + playerRadius) {
                    damagePlayer()
                }

                if (bossDashProgress >= 1f) {
                    dashSubState = BossDashSubState.NONE
                    screenShakeTrauma = maxOf(screenShakeTrauma, 0.55f)
                    shockwaves.add(
                        ShockwaveRing(
                            x = bossX,
                            y = bossY,
                            radius = bossRadius * 0.7f,
                            maxRadius = 460f,
                            expandSpeed = 480f * phaseConfig.projectileSpeedMultiplier,
                            color = primaryColor
                        )
                    )
                    spawnParticleBurst(bossX, bossY, 26, primaryColor, 120f, 440f)
                    activePattern = null
                    patternStateTimer = 0.65f / phaseConfig.fireRateMultiplier
                }
                return
            }
            BossDashSubState.NONE -> Unit
        }

        when (orbitalSubState) {
            OrbitalSubState.TELEGRAPH -> {
                orbitalTimer -= dt
                orbitalAngle += dt * 0.35f
                if (orbitalTimer <= 0f) {
                    orbitalSubState = OrbitalSubState.ACTIVE
                    orbitalTimer = 2.4f
                }
            }
            OrbitalSubState.ACTIVE -> {
                orbitalTimer -= dt
                val rotSpeed = if (bossCurrentPhase == 2) 1.45f else 1.05f
                orbitalAngle += dt * rotSpeed * phaseConfig.fireRateMultiplier
                if (orbitalTimer <= 0f) {
                    orbitalSubState = OrbitalSubState.NONE
                    activePattern = null
                    patternStateTimer = 0.6f
                }
            }
            OrbitalSubState.NONE -> Unit
        }

        // Standard boss drift movement
        val targetOrbitX = arenaWidth * 0.5f + cos(bossPulsePhase * 0.45f) * (arenaWidth * 0.24f)
        val minBossY = topSafeMargin + bossRadius + 30f
        val maxBossY = (arenaHeight - bottomSafeMargin) * 0.55f
        val targetOrbitY = ((minBossY + maxBossY) * 0.5f) + sin(bossPulsePhase * 0.33f) * ((maxBossY - minBossY) * 0.36f)
        val moveDx = targetOrbitX - bossX
        val moveDy = targetOrbitY - bossY
        val moveDist = hypot(moveDx, moveDy).coerceAtLeast(1f)
        val speedScale = if (bossCurrentPhase == 2) 1.25f else 1.0f
        if (moveDist > 8f) {
            bossVx = (moveDx / moveDist) * blueprint.moveSpeed * speedScale
            bossVy = (moveDy / moveDist) * blueprint.moveSpeed * speedScale
            bossX = (bossX + bossVx * dt).coerceIn(bossRadius + 24f, arenaWidth - bossRadius - 24f)
            bossY = (bossY + bossVy * dt).coerceIn(minBossY, maxBossY)
        }

        // Pattern sequencer
        if (activePattern == null) {
            patternStateTimer -= dt
            if (patternStateTimer <= 0f) {
                startNextPattern(phaseConfig)
            }
        } else {
            runActivePattern(dt, phaseConfig)
        }
    }

    private fun startNextPattern(phase: AttackPhaseBlueprint) {
        val list = phase.patterns
        val chosen = list[patternIndex % list.size]
        patternIndex++
        activePattern = chosen
        patternSubTimer = 0f

        when (chosen) {
            AttackPatternType.SPIRAL_BULLET_HELL -> {
                patternDurationTimer = 2.8f
            }
            AttackPatternType.AIMED_BURST_BARRAGE -> {
                burstVolleysRemaining = if (phase.phaseNumber == 2) 5 else 4
                patternDurationTimer = 2.5f
            }
            AttackPatternType.DASH_AND_SHOCKWAVE -> {
                dashSubState = BossDashSubState.TELEGRAPH
                dashTelegraphTimer = 0.65f
                bossDashTargetX = playerX.coerceIn(bossRadius + 40f, arenaWidth - bossRadius - 40f)
                bossDashTargetY = playerY.coerceIn(
                    topSafeMargin + bossRadius + 40f,
                    arenaHeight - bottomSafeMargin - bossRadius - 40f
                )
            }
            AttackPatternType.ORBITAL_LASERS -> {
                orbitalSubState = OrbitalSubState.TELEGRAPH
                orbitalTimer = 0.78f
                orbitalAngle = atan2(playerY - bossY, playerX - bossX) + 0.65f
                orbitalBeamCount = if (phase.phaseNumber == 2) 4 else 2
            }
        }
    }

    private fun runActivePattern(dt: Float, phase: AttackPhaseBlueprint) {
        when (activePattern) {
            AttackPatternType.SPIRAL_BULLET_HELL -> {
                patternDurationTimer -= dt
                patternSubTimer -= dt
                if (patternSubTimer <= 0f) {
                    patternSubTimer = (0.18f / phase.fireRateMultiplier).coerceAtLeast(0.09f)
                    val arms = if (phase.phaseNumber == 2) 6 else 4
                    val speed = 250f * phase.projectileSpeedMultiplier
                    for (i in 0 until arms) {
                        val angle = spiralAngle + (i * (2f * PI.toFloat() / arms))
                        projectiles.add(
                            Projectile(
                                x = bossX + cos(angle) * (bossRadius * 0.75f),
                                y = bossY + sin(angle) * (bossRadius * 0.75f),
                                vx = cos(angle) * speed,
                                vy = sin(angle) * speed,
                                radius = 9f,
                                isPlayerBolt = false,
                                color = primaryColor,
                                damage = 1,
                                life = 5.5f
                            )
                        )
                    }
                    spiralAngle += 0.34f
                }
                if (patternDurationTimer <= 0f) {
                    activePattern = null
                    patternStateTimer = 0.75f / phase.fireRateMultiplier
                }
            }

            AttackPatternType.AIMED_BURST_BARRAGE -> {
                patternSubTimer -= dt
                if (patternSubTimer <= 0f && burstVolleysRemaining > 0) {
                    burstVolleysRemaining--
                    patternSubTimer = (0.30f / phase.fireRateMultiplier).coerceAtLeast(0.16f)

                    // Predictive lead position + AI biasAngleDegrees
                    val leadTime = 0.32f
                    val predictedX = playerX + playerVx * leadTime
                    val predictedY = playerY + playerVy * leadTime
                    val baseAngle = atan2(predictedY - bossY, predictedX - bossX)
                    val biasRadians = Math.toRadians(phase.biasAngleDegrees.toDouble()).toFloat()
                    val centerAngle = baseAngle + biasRadians
                    val speed = 415f * phase.projectileSpeedMultiplier

                    val spreadAngles = listOf(-0.14f, 0f, 0.14f)
                    for (offset in spreadAngles) {
                        val a = centerAngle + offset
                        projectiles.add(
                            Projectile(
                                x = bossX + cos(a) * (bossRadius * 0.8f),
                                y = bossY + sin(a) * (bossRadius * 0.8f),
                                vx = cos(a) * speed,
                                vy = sin(a) * speed,
                                radius = 10f,
                                isPlayerBolt = false,
                                color = secondaryColor,
                                damage = 1,
                                life = 4.2f
                            )
                        )
                    }
                }
                if (burstVolleysRemaining <= 0 && patternSubTimer <= 0f) {
                    activePattern = null
                    patternStateTimer = 0.7f / phase.fireRateMultiplier
                }
            }

            AttackPatternType.DASH_AND_SHOCKWAVE,
            AttackPatternType.ORBITAL_LASERS,
            null -> Unit
        }
    }

    private fun updateProjectiles(dt: Float) {
        val iterator = projectiles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt

            if (p.life <= 0f || p.x < -60f || p.x > arenaWidth + 60f || p.y < -60f || p.y > arenaHeight + 60f) {
                iterator.remove()
                continue
            }

            if (p.isPlayerBolt) {
                val dist = hypot(p.x - bossX, p.y - bossY)
                if (dist <= bossRadius + p.radius) {
                    shotsHit++
                    bossHp = (bossHp - p.damage).coerceAtLeast(0)
                    bossHitFlashTimer = 0.065f
                    spawnParticleBurst(p.x, p.y, 7, Color(0xFF00F0FF), 90f, 260f)
                    iterator.remove()
                }
            } else {
                if (iFramesTimer <= 0f) {
                    val dist = hypot(p.x - playerX, p.y - playerY)
                    if (dist <= playerRadius + p.radius * 0.78f) {
                        damagePlayer()
                        spawnParticleBurst(p.x, p.y, 12, p.color, 100f, 320f)
                        iterator.remove()
                    }
                }
            }
        }
    }

    private fun updateShockwaves(dt: Float) {
        val iterator = shockwaves.iterator()
        while (iterator.hasNext()) {
            val ring = iterator.next()
            ring.radius += ring.expandSpeed * dt
            if (!ring.hasHitPlayer && iFramesTimer <= 0f) {
                val dist = hypot(playerX - ring.x, playerY - ring.y)
                if (kotlin.math.abs(dist - ring.radius) <= 18f) {
                    ring.hasHitPlayer = true
                    damagePlayer()
                }
            }
            if (ring.radius >= ring.maxRadius) {
                iterator.remove()
            }
        }
    }

    private fun updateOrbitalDamage(dt: Float) {
        if (orbitalSubState != OrbitalSubState.ACTIVE || iFramesTimer > 0f) return
        val stepAngle = (2f * PI.toFloat()) / orbitalBeamCount
        for (i in 0 until orbitalBeamCount) {
            val angle = orbitalAngle + i * stepAngle
            val endX = bossX + cos(angle) * orbitalBeamLength
            val endY = bossY + sin(angle) * orbitalBeamLength
            val dist = pointToSegmentDistance(playerX, playerY, bossX, bossY, endX, endY)
            if (dist <= playerRadius + 10f) {
                damagePlayer()
                break
            }
        }
    }

    private fun updateParticles(dt: Float) {
        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val pt = iterator.next()
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.vx *= 0.94f
            pt.vy *= 0.94f
            pt.life -= dt
            if (pt.life <= 0f) iterator.remove()
        }
    }

    private fun damagePlayer() {
        if (iFramesTimer > 0f || isFinished) return
        playerHp = (playerHp - 1).coerceAtLeast(0)
        damageTaken++
        iFramesTimer = 0.85f
        playerHitFlashTimer = 0.2f
        screenShakeTrauma = maxOf(screenShakeTrauma, 0.72f)
        spawnParticleBurst(playerX, playerY, 20, Color(0xFFFF2A5F), 120f, 380f)
        listener.onPlayerHit()
    }

    private fun spawnParticleBurst(
        x: Float,
        y: Float,
        count: Int,
        color: Color,
        speedMin: Float,
        speedMax: Float
    ) {
        if (particles.size > 220) return
        for (i in 0 until count) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val speed = speedMin + Random.nextFloat() * (speedMax - speedMin)
            val life = 0.25f + Random.nextFloat() * 0.35f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    radius = 2.5f + Random.nextFloat() * 4.5f,
                    color = color,
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    private fun finishMatch(victory: Boolean) {
        if (isFinished) return
        isFinished = true
        val avgDist = if (frameCount > 0) (distanceSum / frameCount).toFloat() else 320f
        listener.onMatchFinished(
            MatchTelemetry(
                bossId = blueprint.id,
                bossName = blueprint.name,
                leftDashes = leftDashes,
                rightDashes = rightDashes,
                totalShotsFired = totalShotsFired,
                shotsHit = shotsHit,
                averageDistanceFromBoss = avgDist,
                damageTaken = damageTaken,
                matchDurationSeconds = matchTimeSeconds,
                victory = victory
            )
        )
    }

    private fun pointToSegmentDistance(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 0.0001f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot(px - projX, py - projY)
    }

    companion object {
        const val PLAYER_MAX_HP = 5
        const val DASH_COOLDOWN_SECONDS = 1.5f
        private const val DASH_DURATION_SECONDS = 0.16f
        private const val DASH_IFRAMES_SECONDS = 0.28f
        private const val PLAYER_MOVE_SPEED = 370f
        private const val PLAYER_DASH_SPEED = 1120f
        private const val PLAYER_FIRE_INTERVAL = 0.13f
        private const val PLAYER_BOLT_SPEED = 940f
        private const val PLAYER_BOLT_DAMAGE = 24
    }
}
