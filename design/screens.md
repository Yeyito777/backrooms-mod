# Screen coverage (vanilla 26.3)

Every `Screen` subclass in the 26.3 client sources, how a player reaches it, and which part of the mod styles it.
"done" = restyled before the Dec 7 UI-finish round. Lanes: 1 overlays, 2 worlds-servers, 3 dialogs, 4 options,
5 world-setup, 6 workstations, 7 text-screens, 8 sounds.

| Screen | Reached from | Covered by |
|---|---|---|
| TitleScreen | launch, quitting a world | done: BackroomsTitleScreen |
| PauseScreen | Esc in game | done: BackroomsPauseScreen |
| DeathScreen (+ TitleConfirmScreen) | dying | done: BackroomsDeathScreen (no respawn, so the confirm never shows) |
| LevelLoadingScreen | joining a world/server, dimension change | done: WakingScreen |
| GenericMessageScreen, ProgressScreen | reading/saving world, disconnecting | done: BlackScreen |
| ConnectScreen | joining a server | done: ConnectScreenMixin |
| DisconnectedScreen | kicked / failed to connect | done: BackroomsDisconnectedScreen |
| CreateWorldScreen | Singleplayer > Create New World | done: CreateWorldScreenMixin |
| OptionsScreen | — (title/pause use OptionsColumns) | done: OptionsColumns |
| InventoryScreen, ContainerScreen, ShulkerBoxScreen, DispenserScreen, HopperScreen, CraftingScreen | E, opening storage, workbench | done: PaperDollScreen |
| CreativeModeInventoryScreen | E in creative | done: CreativeModeInventoryScreenMixin |
| ChatScreen, InBedChatScreen | T, /, sleeping | 1 overlays |
| SelectWorldScreen, EditWorldScreen, OptimizeWorldScreen | Singleplayer list, Edit | 2 worlds-servers: title screen opens at Singleplayer (GuiMixin); a world's column (WorldColumns) replaces Edit; OptimizeWorldScreenMixin |
| JoinMultiplayerScreen, ManageServerScreen, DirectJoinServerScreen | Multiplayer list, Add / Edit / Direct Connect | 2 worlds-servers: title screen opens at Multiplayer (GuiMixin); server / Add Server / Direct Connect columns in BackroomsTitleScreen (the vanilla screens are never opened) |
| WorldOptionsScreen | pause > Open to LAN | 2 worlds-servers: WorldOptionsScreenMixin |
| CreditsAndAttributionScreen, WinScreen | title > Credits; End poem after the dragon | 2 worlds-servers: BackroomsCreditsScreen (GuiMixin); WinScreenMixin |
| ConfirmScreen, AlertScreen, ConfirmLinkScreen, PrivacyConfirmLinkScreen | delete/quit confirms, errors, links everywhere | 3 dialogs |
| BackupConfirmScreen | opening a world from an older version / Edit > Backup | 3 dialogs |
| RecoverWorldDataScreen, DatapackLoadFailureScreen, FileFixerProgressScreen, FileFixerAbortedScreen | opening a broken / old world | 3 dialogs |
| ConfirmExperimentalFeaturesScreen (+ DetailsScreen) | opening/creating a world with experiments | 3 dialogs |
| PackConfirmScreen (ClientCommonPacketListenerImpl) | server resource pack prompt | 3 dialogs |
| AccessibilityOnboardingScreen | very first launch | 3 dialogs |
| WarningScreen, SafetyScreen, CodeOfConductScreen | first Multiplayer visit; server code of conduct | 3 dialogs |
| OutOfMemoryScreen, ErrorScreen, GenericWaitingScreen, NoticeWithLinkScreen, PopupScreen | out of memory; language/world list errors; report sending, world backups; pack / world notices | 3 dialogs |
| UnsupportedGraphicsWarningScreen | Video > Graphics on weak GPUs | 3 dialogs |
| TelemetryInfoScreen | Options > Telemetry Data | 3 dialogs |
| ServerReconfigScreen | server sends you back to configuration | 3 dialogs |
| dialog/* (SimpleDialogScreen, MultiButtonDialogScreen, DialogListDialogScreen, ServerLinksDialogScreen, WaitingForResponseScreen, WarningScreen) | server-sent dialogs, server links (pause) | 3 dialogs |
| FriendsListConfirmScreen | first time opening the friends list | 3 dialogs |
| RestrictionsScreen | chat restrictions notice, Open to LAN > Restrictions | 3 dialogs |
| GameModeSwitcherScreen | F3+F4 (operators) | 3 dialogs |
| OptionsSubScreen family: Controls, KeyBinds, Language, Chat, SkinCustomization, Accessibility, Video, Sound, Mouse, Font, Online | Options columns > More / sub-items | 4 options |
| DebugOptionsScreen | F3+F6 | 4 options |
| PackSelectionScreen | Options > Resource Packs, Create World > Data Packs | 5 world-setup |
| ExperimentsScreen, WorldCreationGameRulesScreen, InWorldGameRulesScreen, CreateFlatWorldScreen, PresetFlatWorldScreen, CreateBuffetWorldScreen | Create World > More / Customize; in-game game rules | 5 world-setup |
| Furnace / BlastFurnace / Smoker, BrewingStand, Enchantment, Anvil, Grindstone, Smithing, Stonecutter, Loom, CartographyTable, Crafter, Beacon, Merchant, HorseInventory, NautilusInventory, Lectern | using the block / mount / villager | 6 workstations |
| SignEdit, HangingSignEdit, BookView, BookEdit, BookSign | placing a sign, reading/writing books | 7 text-screens |
| CommandBlockEdit, MinecartCommandBlockEdit, StructureBlockEdit, JigsawBlockEdit, TestBlockEdit, TestInstanceBlockEdit | using those blocks (creative, op) | 7 text-screens |
| AdvancementsScreen, StatsScreen | L; (no pause entry) | 7 text-screens |
| SocialInteractionsScreen, FriendsOverlayScreen, ReportPlayerScreen, ChatReportScreen, NameReportScreen, SkinReportScreen, ReportReasonSelectionScreen, ChatSelectionScreen, DiscardReportWarningScreen | P; friends key; reporting | 7 text-screens |
| RealmsScreen family | not reachable: the title screen has no Realms entry | none |
