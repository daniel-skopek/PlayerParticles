package dev.esophose.playerparticles.styles;

import dev.esophose.playerparticles.PlayerParticles;
import dev.esophose.playerparticles.particles.PParticle;
import dev.esophose.playerparticles.particles.ParticlePair;
import dev.rosewood.rosegarden.config.CommentedFileConfiguration;
import dev.rosewood.rosegarden.utils.NMSUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;

public class ParticleStyleArrows extends ConfiguredParticleStyle implements Listener {

    private final Deque<LaunchedProjectile> projectiles;
    private final boolean is114;

    private int maxArrowsPerPlayer;
    private boolean onlySpawnIfFlying;
    private List<String> projectileEntityNames;
    private int arrowTrackingTime;
    private boolean disableCritParticles;
    private boolean criticalOnly;

    protected ParticleStyleArrows() {
        super("arrows", false, false, 0);

        this.projectiles = new ConcurrentLinkedDeque<>();
        this.is114 = NMSUtil.getVersionNumber() >= 14;

        // Removes all arrows that are considered dead or too old to be tracked
        PlayerParticles.getInstance().getScheduler().runTaskTimer(() -> {
            this.projectiles.removeIf(launchedProjectile -> {
                Projectile projectile = launchedProjectile.getProjectile();
                if (!projectile.isValid())
                    return true;
                return !NMSUtil.isFolia() && this.arrowTrackingTime != -1 && projectile.getTicksLived() >= this.arrowTrackingTime;
            });
        }, 0L, 5L);

        // Samples the projectile state on the thread that owns each projectile, the particle task reading it runs async
        PlayerParticles.getInstance().getScheduler().runTaskTimer(() -> {
            for (LaunchedProjectile launchedProjectile : this.projectiles)
                launchedProjectile.scheduleSample();
        }, 0L, 1L);
    }

    @Override
    public List<PParticle> getParticles(ParticlePair particle, Location location) {
        List<PParticle> particles = new ArrayList<>();

        int count = 0;

        for (LaunchedProjectile launchedProjectile : this.projectiles) {
            // This may run async, only read the sampled state of the projectile
            ProjectileSnapshot snapshot = launchedProjectile.getSnapshot();
            if (snapshot == null)
                continue;

            if (this.onlySpawnIfFlying && snapshot.isOnGround())
                continue;

            if (launchedProjectile.getShooter().equals(particle.getOwnerUniqueId())) {
                particles.add(PParticle.builder(snapshot.getLocation()).offsets(0.05F, 0.05F, 0.05F).build());
                count++;
            }
            
            if (count >= this.maxArrowsPerPlayer)
                break;
        }

        return particles;
    }

    @Override
    public void updateTimers() {

    }

    @Override
    protected List<String> getGuiIconMaterialNames() {
        return Collections.singletonList("BOW");
    }

    @Override
    public boolean hasLongRangeVisibility() {
        return true;
    }

    /**
     * The event used to get all projectiles fired by players
     * Adds all projectiles fired from players to the queue
     *
     * @param event The ProjectileLaunchEvent
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player))
            return;

        String entityName = event.getEntity().getType().name();
        if (this.projectileEntityNames.contains(entityName)) {
            Projectile projectile = event.getEntity();
            UUID shooter = ((Player) projectile.getShooter()).getUniqueId();
            
            // To disable crit particles, set arrow crit to false, and restore on ProjectileHitEvent
            boolean isCritical = false;
            if (this.disableCritParticles && isArrow(projectile)) {
                isCritical = isArrowCritical(projectile);
                if (this.criticalOnly && !isCritical)
                    return;
                
                setArrowCritical(projectile, false);
            }
            
            LaunchedProjectile launchedProjectile = new LaunchedProjectile(projectile, shooter, isCritical);
            launchedProjectile.sample(); // The event is called on the thread that owns the projectile
            this.projectiles.addFirst(launchedProjectile);
        }
    }
    
    /**
     * Restores the criticality of arrows as they hit something,
     * if the arrow was set no longer critical by the plugin
     *
     * @param event The ProjectileHitEvent
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!this.disableCritParticles)
            return;
        
        Projectile projectile = event.getEntity();
        if (!isArrow(projectile))
            return;
        
        for (LaunchedProjectile launchedProjectile : this.projectiles) {
            if (!launchedProjectile.getProjectile().equals(projectile))
                continue;
            
            setArrowCritical(projectile, launchedProjectile.isCritical());
            break;
        }
    }
    
    private boolean isArrow(Projectile projectile) {
        return projectile.getType().name().contains("ARROW");
    }
    
    // Should only be called if the entity is an arrow
    private boolean isArrowCritical(Projectile projectile) {
        return is114 ? ((AbstractArrow) projectile).isCritical() : ((Arrow) projectile).isCritical();
    }
    
    // Should only be called if the entity is an arrow
    private void setArrowCritical(Projectile projectile, boolean critical) {
        if (is114) {
            ((AbstractArrow) projectile).setCritical(critical);
        } else {
            ((Arrow) projectile).setCritical(critical);
        }           
    }

    @Override
    protected void setDefaultSettings(CommentedFileConfiguration config) {
        this.setIfNotExists("max-arrows-per-player", 10, "The max number of arrows that will spawn particles per player");
        this.setIfNotExists("only-spawn-if-flying", false, "Only spawn particles while the arrow is still in the air");
        this.setIfNotExists("arrow-entities", Arrays.asList("ARROW", "SPECTRAL_ARROW", "TIPPED_ARROW"), "The name of the projectile entities that are counted as arrows");
        this.setIfNotExists("arrow-tracking-time", 1200, "The maximum number of ticks to track an arrow for", "Set to -1 to disable (not recommended)");
        this.setIfNotExists("disable-crit-particles", false, "Disable vanilla critical particles of crossbow/fully", "charged bow arrows to make the trail more visible");
        this.setIfNotExists("critical-only", false, "Only show particles on arrows when they are critical", "Requires disable-crit-particles: true.");
    }

    @Override
    protected void loadSettings(CommentedFileConfiguration config) {
        this.maxArrowsPerPlayer = config.getInt("max-arrows-per-player");
        this.onlySpawnIfFlying = config.getBoolean("only-spawn-if-flying");
        this.projectileEntityNames = config.getStringList("arrow-entities");
        this.arrowTrackingTime = config.getInt("arrow-tracking-time");
        this.disableCritParticles = config.getBoolean("disable-crit-particles");
        this.criticalOnly = config.getBoolean("critical-only");
    }

    private static class LaunchedProjectile {

        private final Projectile projectile;
        private final UUID shooter;
        private final boolean isCritical;
        private volatile ProjectileSnapshot snapshot;

        public LaunchedProjectile(Projectile projectile, UUID shooter, boolean isCritical) {
            this.projectile = projectile;
            this.shooter = shooter;
            this.isCritical = isCritical;
        }

        public Projectile getProjectile() {
            return this.projectile;
        }

        public UUID getShooter() {
            return this.shooter;
        }
        
        public boolean isCritical() {
            return isCritical;
        }

        /**
         * @return The last sampled state of the projectile, or null if not sampled yet
         */
        public ProjectileSnapshot getSnapshot() {
            return this.snapshot;
        }

        /**
         * Samples the projectile state, must be called on the thread that owns the projectile
         */
        public void sample() {
            if (this.projectile.isValid())
                this.snapshot = new ProjectileSnapshot(this.projectile.getLocation(), this.projectile.isOnGround());
        }

        /**
         * Samples the projectile state on the thread that owns the projectile
         */
        public void scheduleSample() {
            if (PlayerParticles.getInstance().getScheduler().isEntityThread(this.projectile)) {
                this.sample();
            } else {
                PlayerParticles.getInstance().getScheduler().runTaskAtEntity(this.projectile, this::sample);
            }
        }

    }

    /**
     * An immutable snapshot of a projectile's state, safe to read from any thread
     */
    private static final class ProjectileSnapshot {

        private final Location location;
        private final boolean onGround;

        private ProjectileSnapshot(Location location, boolean onGround) {
            this.location = location;
            this.onGround = onGround;
        }

        public Location getLocation() {
            return this.location.clone();
        }

        public boolean isOnGround() {
            return this.onGround;
        }

    }

}
