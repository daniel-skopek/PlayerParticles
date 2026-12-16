package dev.esophose.playerparticles.particles;

import dev.esophose.playerparticles.api.PlayerParticlesAPI;
import dev.esophose.playerparticles.config.Settings;
import dev.esophose.playerparticles.styles.ParticleStyle;
import dev.esophose.playerparticles.util.ParticleUtils;
import dev.rosewood.rosegarden.utils.NMSUtil;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class PPlayer {

    /**
     * The UUID of the player
     */
    private final UUID playerUUID;

    /**
     * Cached instance of the player
     */
    private volatile Player cachedPlayer;

    /**
     * A map of ParticleGroups this player has, the active particle group has an id of null
     */
    private Map<String, ParticleGroup> particleGroups;

    /**
     * A map of FixedParticleEffects this user has applied
     */
    private Map<Integer, FixedParticleEffect> fixedParticles;
    
    /**
     * If True, the player will not see any particles spawned by the plugin
     */
    private boolean particlesHidden;

    /**
     * If True, the player will not see their own particles spawned by the plugin (excludes fixed effects)
     */
    private boolean particlesHiddenSelf;
    
    /**
     * If the player is moving
     */
    private boolean isMoving;

    /**
     * If the player is in combat
     */
    private boolean inCombat;

    /**
     * If the player is in an allowed region
     */
    private volatile boolean inAllowedRegion;

    /**
     * If the player is in a limited region
     */
    private volatile boolean inLimitedRegion;

    /**
     * The state of the player sampled on the thread that owns the player, used by the async particle task
     */
    private volatile PlayerSnapshot snapshot;

    /**
     * Constructs a new PPlayer
     * 
     * @param uuid The player UUID
     * @param particleGroups The ParticleGroups this PPlayer has
     * @param fixedParticles The FixedParticleEffects this PPlayer has
     * @param particlesHidden If this player has all particles hidden from view
     * @param particlesHiddenSelf If this player has their own particles hidden from view
     */
    public PPlayer(UUID uuid, Map<String, ParticleGroup> particleGroups, Map<Integer, FixedParticleEffect> fixedParticles, boolean particlesHidden, boolean particlesHiddenSelf) {
        this.playerUUID = uuid;
        this.particleGroups = particleGroups;
        this.fixedParticles = fixedParticles;
        
        this.particlesHidden = particlesHidden;
        this.particlesHiddenSelf = particlesHiddenSelf;

        this.isMoving = false;
        this.inCombat = false;
        this.inAllowedRegion = true;
        this.inLimitedRegion = false;
    }

    /**
     * Gets the player's UUID
     * 
     * @return The player's UUID
     */
    public UUID getUniqueId() {
        return this.playerUUID;
    }

    /**
     * @return the underlying CommandSender who executed the command
     */
    public Player getPlayer() {
        if (this.cachedPlayer == null)
            this.cachedPlayer = Bukkit.getPlayer(this.playerUUID);
        return this.cachedPlayer;
    }

    /**
     * Clears the cached player to prevent the reference from lingering
     */
    public void clearCachedPlayer() {
        this.cachedPlayer = null;
        this.snapshot = null;
    }

    /**
     * Samples the state of the player needed to spawn particles off the main thread.
     * Must be called on the thread that owns the player (the main thread or the player's region thread on Folia).
     *
     * @param player The player to sample
     */
    public void updateSnapshot(Player player) {
        if (!player.isOnline()) {
            this.snapshot = null;
            return;
        }

        this.snapshot = new PlayerSnapshot(player.getLocation(), player.getEyeHeight(), ParticleUtils.isPlayerInvisible(player),
                NMSUtil.getVersionNumber() >= 8 && player.getGameMode() == GameMode.SPECTATOR);
    }

    /**
     * @return The last sampled state of the player, or null if the player is offline or has not been sampled yet
     */
    public PlayerSnapshot getSnapshot() {
        return this.snapshot;
    }
    
    /**
     * Gets the underlying CommandSender who executed the command
     * 
     * @return The destination for messages
     */
    public CommandSender getUnderlyingExecutor() {
        return this.getPlayer();
    }
    
    /**
     * Gets if the Player can see particles spawned by the plugin or not
     * 
     * @return True if the player can see particles, otherwise false
     */
    public boolean canSeeParticles() {
        return !this.particlesHidden;
    }

    /**
     * Gets if the Player can see their own particles spawned by the plugin or not
     *
     * @return True if the player can see their own particles, otherwise false
     */
    public boolean canSeeOwnParticles() {
        return !this.particlesHiddenSelf;
    }
    
    /**
     * Sets if the player can see particles spawned by the plugin or not
     * 
     * @param hidden True if the player can see particles, otherwise false
     */
    public void setParticlesHidden(boolean hidden) {
        this.particlesHidden = hidden;
    }

    /**
     * Sets if the player can see their own particles spawned by the plugin or not
     *
     * @param hidden True if the player can see their own particles, otherwise false
     */
    public void setParticlesHiddenSelf(boolean hidden) {
        this.particlesHiddenSelf = hidden;
    }

    /**
     * Get a map of ParticleGroups this user has saved
     * 
     * @return A List of ParticleGroups this player has
     */
    public Map<String, ParticleGroup> getParticleGroups() {
        return this.particleGroups;
    }
    
    /**
     * Sets the player's movement state
     * 
     * @param isMoving true if the player is moving, otherwise false if they are standing still
     */
    public void setMoving(boolean isMoving) {
        this.isMoving = isMoving;
    }
    
    /**
     * @return true if the player is moving, otherwise false
     */
    public boolean isMoving() {
        return this.isMoving;
    }

    /**
     * Sets the player's combat state
     *
     * @param inCombat true if the player is in combat, otherwise false
     */
    public void setInCombat(boolean inCombat) {
        this.inCombat = inCombat;
    }

    /**
     * @return true if the player is in combat, otherwise false
     */
    public boolean isInCombat() {
        return this.inCombat;
    }

    /**
     * Sets the player's allowed region state
     *
     * @param inAllowedRegion true if the player is in an allowed region, otherwise false
     */
    public void setInAllowedRegion(boolean inAllowedRegion) {
        this.inAllowedRegion = inAllowedRegion;
    }

    /**
     * @return true if the player is in an allowed region, otherwise false
     */
    public boolean isInAllowedRegion() {
        return this.inAllowedRegion;
    }

    /**
     * Sets the player's limited region state
     *
     * @param inLimitedRegion true if the player is in an allowed region, otherwise false
     */
    public void setInLimitedRegion(boolean inLimitedRegion) {
        this.inLimitedRegion = inLimitedRegion;
    }

    /**
     * @return true if the player is in a limited region, otherwise false
     */
    public boolean isInLimitedRegion() {
        return this.inLimitedRegion;
    }

    /**
     * Gets a ParticleGroup this player has by its name
     * 
     * @param name The name of the ParticleGroup
     * @return The target named ParticleGroup
     */
    public ParticleGroup getParticleGroupByName(String name) {
        return this.particleGroups.get(name.toLowerCase());
    }

    /**
     * Get the effect/style/data for particles this player has set
     * 
     * @return A List of ParticlePairs this player has set
     */
    public Collection<ParticlePair> getActiveParticles() {
        return this.getActiveParticleGroup().getParticles().values();
    }

    /**
     * Get the PPlayer's active ParticleGroup
     * 
     * @return A ParticleGroup of this player's active particles
     */
    public ParticleGroup getActiveParticleGroup() {
        return this.particleGroups.get(ParticleGroup.DEFAULT_NAME);
    }

    /**
     * Get all ParticlePairs with a style matching the input
     * 
     * @param style The style to match
     * @return A List of ParticlePairs with a matching style
     */
    public Set<ParticlePair> getActiveParticlesForStyle(ParticleStyle style) {
        return this.getActiveParticles().stream().filter(x -> x.getStyle().equals(style)).collect(Collectors.toSet());
    }

    /**
     * Get a ParticlePair by its id
     * 
     * @param id The id of the ParticlePair
     * @return A ParticlePair with the given id, otherwise null
     */
    public ParticlePair getActiveParticle(int id) {
        return this.getActiveParticleGroup().getParticles().get(id);
    }

    /**
     * Get the effect/style/data for all fixed particles this has has set
     * 
     * @return A collection of FixedParticleEffects this player has set
     */
    public Collection<FixedParticleEffect> getFixedParticles() {
        return this.fixedParticles.values();
    }

    /**
     * Get a map of the effect/style/data for all fixed particles this has has set
     *
     * @return A map of FixedParticleEffects this player has set
     */
    public Map<Integer, FixedParticleEffect> getFixedParticlesMap() {
        return this.fixedParticles;
    }

    /**
     * Get a FixedParticleEffect this player owns by id
     * 
     * @param id The id
     * @return The FixedParticleEffect the player owns
     */
    public FixedParticleEffect getFixedEffectById(int id) {
        return this.fixedParticles.get(id);
    }

    /**
     * Gets a set of ids of all fixed effect this player has
     * 
     * @return A set of Integer ids this player's fixed effects have
     */
    public Set<Integer> getFixedEffectIds() {
        return this.fixedParticles.keySet();
    }

    /**
     * Adds a fixed effect
     * 
     * @param fixedEffect The fixed effect to add
     */
    public void addFixedEffect(FixedParticleEffect fixedEffect) {
        this.fixedParticles.put(fixedEffect.getId(), fixedEffect);
    }

    /**
     * Removes a fixed effect for the given pplayer with the given id
     * 
     * @param id The id of the fixed effect to remove
     */
    public void removeFixedEffect(int id) {
        this.fixedParticles.remove(id);
    }

    /**
     * Gets the next Id for a player's fixed effects
     * 
     * @return The next available fixed effect id
     */
    public int getNextFixedEffectId() {
        return ParticleUtils.getSmallestPositiveInt(this.fixedParticles.keySet().stream().mapToInt(Integer::intValue).toArray());
    }

    /**
     * Gets the next Id for a player's active particles
     * 
     * @return The next available active particle id
     */
    public int getNextActiveParticleId() {
        return ParticleUtils.getSmallestPositiveInt(this.getActiveParticles().stream().mapToInt(ParticlePair::getId).toArray());
    }
    
    /**
     * Gets the primary particle (ID 1) for the PPlayer
     * 
     * @return The particle with an ID of 1 for the PPlayer or a new one if one doesn't exist
     */
    public ParticlePair getPrimaryParticle() {
        ParticlePair primaryParticle = this.getActiveParticle(1);
        if (primaryParticle == null)
            primaryParticle = ParticlePair.getNextDefault(this);
        return primaryParticle;
    }

    public void loadPresetGroup(Collection<ParticlePair> particles) {
        ParticleGroup activeGroup = this.getActiveParticleGroup();
        if (Settings.PRESET_GROUPS_ALLOW_OVERLAPPING.get()) {
            List<Integer> existingIds = new ArrayList<>(activeGroup.getParticles().keySet());
            for (ParticlePair particle : particles) {
                int newId = ParticleUtils.getSmallestPositiveInt(existingIds.stream().mapToInt(Integer::intValue).toArray());
                existingIds.add(newId);
                ParticlePair clonedParticle = particle.clone(newId);
                clonedParticle.setOwner(this);
                if (Settings.PRESET_GROUPS_OVERLAPPING_ONE_PER_STYLE.get())
                    activeGroup.getParticles().values().removeIf(p -> p.getStyle().equals(clonedParticle.getStyle()));
                activeGroup.getParticles().put(clonedParticle.getId(), clonedParticle);
            }
        } else {
            activeGroup.getParticles().clear();
            for (ParticlePair particle : particles) {
                ParticlePair clonedParticle = particle.clone();
                clonedParticle.setOwner(this);
                activeGroup.getParticles().put(clonedParticle.getId(), clonedParticle);
            }
        }

        PlayerParticlesAPI.getInstance().savePlayerParticleGroup(this.getPlayer(), activeGroup);
    }

    /**
     * An immutable snapshot of the player state that is safe to read from any thread
     */
    public static final class PlayerSnapshot {

        private final Location location;
        private final double eyeHeight;
        private final boolean invisible;
        private final boolean spectator;

        private PlayerSnapshot(Location location, double eyeHeight, boolean invisible, boolean spectator) {
            this.location = location;
            this.eyeHeight = eyeHeight;
            this.invisible = invisible;
            this.spectator = spectator;
        }

        /**
         * @return A copy of the sampled player location
         */
        public Location getLocation() {
            return this.location.clone();
        }

        /**
         * @return A copy of the sampled player eye location
         */
        public Location getEyeLocation() {
            return this.location.clone().add(0, this.eyeHeight, 0);
        }

        public World getWorld() {
            return this.location.getWorld();
        }

        public double getX() {
            return this.location.getX();
        }

        public double getY() {
            return this.location.getY();
        }

        public double getZ() {
            return this.location.getZ();
        }

        /**
         * @return true if the player's particles should be hidden because they are invisible
         */
        public boolean isInvisible() {
            return this.invisible;
        }

        public boolean isSpectator() {
            return this.spectator;
        }

    }

}
