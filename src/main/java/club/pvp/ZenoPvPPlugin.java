package club.pvp;

import club.pvp.arena.ArenaManager;
import club.pvp.command.CosmeticsCommand;
import club.pvp.command.DiscordCommand;
import club.pvp.command.FriendCommand;
import club.pvp.command.DuelCommand;
import club.pvp.command.EloCommand;
import club.pvp.command.LeaveCommand;
import club.pvp.command.ZenoPvPCommand;
import club.pvp.command.StatsCommand;
import club.pvp.duel.DuelManager;
import club.pvp.friend.FriendManager;
import club.pvp.kit.KitEditorListener;
import club.pvp.kit.KitManager;
import club.pvp.listener.AdvancementListener;
import club.pvp.listener.ArenaProtectionListener;
import club.pvp.listener.ChatListener;
import club.pvp.listener.LobbyListener;
import club.pvp.listener.MenuListener;
import club.pvp.lobby.LobbyManager;
import club.pvp.listener.MatchListener;
import club.pvp.match.MatchManager;
import club.pvp.command.PartyCommand;
import club.pvp.command.RematchCommand;
import club.pvp.command.SpectateCommand;
import club.pvp.command.TournamentCommand;
import club.pvp.party.PartyListener;
import club.pvp.party.PartyManager;
import club.pvp.kit.PlayerKits;
import club.pvp.tournament.TournamentManager;
import club.pvp.util.ServerTuning;
import club.pvp.util.Settings;
import club.pvp.queue.QueueManager;
import club.pvp.ranked.EloManager;
import club.pvp.stats.StatsManager;
import club.pvp.vip.PlayerCosmetics;
import club.pvp.vip.RankManager;
import club.pvp.vip.TabListTags;
import club.pvp.vip.VipListener;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class ZenoPvPPlugin extends JavaPlugin {

    public static NamespacedKey ITEM_KEY;

    private Settings settings;
    private StatsManager statsManager;
    private KitManager kitManager;
    private ArenaManager arenaManager;
    private MatchManager matchManager;
    private QueueManager queueManager;
    private PartyManager partyManager;
    private LobbyManager lobbyManager;
    private KitEditorListener kitEditor;
    private PartyListener partyListener;
    private PlayerKits playerKits;
    private RankManager rankManager;
    private PlayerCosmetics playerCosmetics;
    private VipListener vipListener;
    private TabListTags tabListTags;
    private EloManager eloManager;
    private DuelManager duelManager;
    private TournamentManager tournamentManager;
    private FriendManager friendManager;

    @Override
    public void onEnable() {
        ITEM_KEY = new NamespacedKey(this, "zenopvp_item");

        saveDefaultConfig();
        settings = new Settings(this);
        statsManager = new StatsManager(this);
        kitManager = new KitManager(this);
        arenaManager = new ArenaManager(this);
        matchManager = new MatchManager(this);
        queueManager = new QueueManager(this);
        partyManager = new PartyManager(this);
        lobbyManager = new LobbyManager(this);
        kitEditor = new KitEditorListener(this);
        partyListener = new PartyListener(this);
        playerKits = new PlayerKits(this);
        rankManager = new RankManager(this);
        playerCosmetics = new PlayerCosmetics(this);
        vipListener = new VipListener(this);
        tabListTags = new TabListTags(this);
        eloManager = new EloManager(this);
        duelManager = new DuelManager(this);
        tournamentManager = new TournamentManager(this);
        friendManager = new FriendManager(this);

        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        getServer().getPluginManager().registerEvents(new LobbyListener(this), this);
        getServer().getPluginManager().registerEvents(new MatchListener(this), this);
        getServer().getPluginManager().registerEvents(new ArenaProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(kitEditor, this);
        getServer().getPluginManager().registerEvents(vipListener, this);
        getServer().getPluginManager().registerEvents(tabListTags, this);
        getServer().getOnlinePlayers().forEach(tabListTags::apply);
        getServer().getScheduler().runTaskTimer(this,
                () -> getServer().getOnlinePlayers().forEach(tabListTags::apply), 200L, 200L);
        getServer().getPluginManager().registerEvents(duelManager, this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);

        ServerTuning tuning = new ServerTuning(this);
        tuning.apply();
        getServer().getPluginManager().registerEvents(tuning, this);

        ZenoPvPCommand main = new ZenoPvPCommand(this);
        PluginCommand pc = getCommand("zenopvp");
        pc.setExecutor(main);
        pc.setTabCompleter(main);

        PluginCommand stats = getCommand("stats");
        StatsCommand statsCommand = new StatsCommand(this);
        stats.setExecutor(statsCommand);
        stats.setTabCompleter(statsCommand);

        EloCommand eloCommand = new EloCommand(this);
        PluginCommand elo = getCommand("elo");
        elo.setExecutor(eloCommand);
        elo.setTabCompleter(eloCommand);

        LeaveCommand leaveCommand = new LeaveCommand(this);
        getCommand("leave").setExecutor(leaveCommand);
        getCommand("resign").setExecutor(leaveCommand);

        getCommand("rematch").setExecutor(new RematchCommand(this));

        FriendCommand friendCommand = new FriendCommand(this);
        getCommand("friend").setExecutor(friendCommand);
        getCommand("friend").setTabCompleter(friendCommand);

        PartyCommand party = new PartyCommand(this);
        PluginCommand pcmd = getCommand("party");
        pcmd.setExecutor(party);
        pcmd.setTabCompleter(party);

        DuelCommand duelCommand = new DuelCommand(this);
        getCommand("duel").setExecutor(duelCommand);
        getCommand("duelaccept").setExecutor(duelCommand);
        getCommand("dueldeny").setExecutor(duelCommand);

        TournamentCommand tournamentCommand = new TournamentCommand(this);
        PluginCommand tcmd = getCommand("tournament");
        tcmd.setExecutor(tournamentCommand);
        tcmd.setTabCompleter(tournamentCommand);

        getCommand("discord").setExecutor(new DiscordCommand());

        CosmeticsCommand cosmeticsCommand = new CosmeticsCommand(this);
        PluginCommand ccmd = getCommand("cosmetics");
        ccmd.setExecutor(cosmeticsCommand);
        getServer().getPluginManager().registerEvents(cosmeticsCommand, this);

        PluginCommand scmd = getCommand("spectate");
        SpectateCommand spectateCommand = new SpectateCommand(this);
        scmd.setExecutor(spectateCommand);
        scmd.setTabCompleter(spectateCommand);
        getServer().getPluginManager().registerEvents(new AdvancementListener(), this);

        getLogger().info("Enabled with " + arenaManager.templates().size() + " arena template(s) and "
                + kitManager.kits().size() + " kit(s).");
    }

    public Settings settings() { return settings; }
    public StatsManager stats() { return statsManager; }
    public KitManager kits() { return kitManager; }
    public ArenaManager arenas() { return arenaManager; }
    public MatchManager matches() { return matchManager; }
    public QueueManager queues() { return queueManager; }
    public PartyManager parties() { return partyManager; }
    public LobbyManager lobby() { return lobbyManager; }
    public KitEditorListener kitEditor() { return kitEditor; }
    public PartyListener partyListener() { return partyListener; }
    public PlayerKits playerKits() { return playerKits; }
    public RankManager ranks() { return rankManager; }
    public PlayerCosmetics cosmetics() { return playerCosmetics; }

    public TabListTags tabTags() { return tabListTags; }
    public VipListener vip() { return vipListener; }
    public EloManager elo() { return eloManager; }
    public DuelManager duels() { return duelManager; }
    public TournamentManager tournaments() { return tournamentManager; }
    public FriendManager friends() { return friendManager; }
}
