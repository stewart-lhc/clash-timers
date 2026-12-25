export interface WorkerEnv {
  UPSTREAM_BASE_URL?: string;
  CLASHKING_BASE_URL?: string;
  STATIC_DATA_URL?: string;
  NEWS_BLOG_URL?: string;
  WHITELIST_IP_HINT?: string;
  SUPERCELL_API_KEY?: string;
  APP_CLIENT_TOKEN?: string;
  SYNC_ADMIN_TOKEN?: string;
  LIBRARY_DB?: D1Database;
  LIBRARY_MEDIA?: R2Bucket;
}

export interface RawIconUrls {
  tiny?: string;
  small?: string;
  medium?: string;
  large?: string;
}

export interface RawLeagueTierOrLeague {
  id?: number;
  name?: string;
  iconUrls?: RawIconUrls;
}

export interface RawEquipmentItem {
  name: string;
  level: number;
  maxLevel: number;
  village?: string;
}

export interface RawHeroItem {
  name: string;
  level: number;
  maxLevel: number;
  village?: string;
  equipment?: RawEquipmentItem[];
}

export interface RawUnitItem {
  name: string;
  level: number;
  maxLevel: number;
  village?: string;
  superTroopIsActive?: boolean;
}

export interface RawLegendSeason {
  rank?: number;
  trophies?: number;
}

export interface RawAchievement {
  name: string;
  stars?: number;
  value?: number;
  target?: number;
  info?: string;
  completionInfo?: string | null;
  village?: string;
}

export interface RawPlayer {
  tag: string;
  name: string;
  townHallLevel?: number;
  townHallWeaponLevel?: number;
  builderHallLevel?: number;
  expLevel?: number;
  trophies?: number;
  bestTrophies?: number;
  builderBaseTrophies?: number;
  bestBuilderBaseTrophies?: number;
  warStars?: number;
  attackWins?: number;
  defenseWins?: number;
  role?: string;
  warPreference?: string;
  donations?: number;
  donationsReceived?: number;
  clanCapitalContributions?: number;
  clan?: {
    tag: string;
    name: string;
    clanLevel?: number;
    badgeUrls?: RawIconUrls;
  };
  league?: RawLeagueTierOrLeague;
  leagueTier?: RawLeagueTierOrLeague;
  builderBaseLeague?: { id?: number; name?: string };
  legendStatistics?: {
    legendTrophies?: number;
    currentSeason?: RawLegendSeason;
    previousSeason?: RawLegendSeason;
    bestSeason?: RawLegendSeason;
  };
  heroes?: RawHeroItem[];
  heroEquipment?: RawEquipmentItem[];
  troops?: RawUnitItem[];
  spells?: RawUnitItem[];
  achievements?: RawAchievement[];
}

export interface RawClanMember {
  tag: string;
  name: string;
  role?: string;
  townHallLevel?: number;
  trophies?: number;
  donations?: number;
  donationsReceived?: number;
  clanRank?: number;
}

export interface RawClan {
  tag: string;
  name: string;
  clanLevel?: number;
  members?: number;
  warFrequency?: string;
  warWinStreak?: number;
  warWins?: number;
  isWarLogPublic?: boolean;
  warLeague?: { id?: number; name?: string };
  capitalLeague?: { id?: number; name?: string };
  clanCapital?: {
    capitalHallLevel?: number;
    districts?: Array<{ id?: number; name?: string; districtHallLevel?: number }>;
  };
  badgeUrls?: RawIconUrls;
  memberList?: RawClanMember[];
}

export interface RawWarAttack {
  attackerTag: string;
  defenderTag: string;
  stars: number;
  destructionPercentage: number;
  order?: number;
}

export interface RawWarMember {
  tag: string;
  name: string;
  townhallLevel?: number;
  mapPosition?: number;
  attacks?: RawWarAttack[];
  opponentAttacks?: number;
  bestOpponentAttack?: RawWarAttack;
}

export interface RawWarClan {
  tag?: string;
  name?: string;
  clanLevel?: number;
  stars?: number;
  destructionPercentage?: number;
  attacks?: number;
  badgeUrls?: RawIconUrls;
  members?: RawWarMember[];
}

export interface RawWar {
  state?: string;
  teamSize?: number;
  attacksPerMember?: number;
  battleModifier?: string;
  preparationStartTime?: string;
  startTime?: string;
  endTime?: string;
  clan?: RawWarClan;
  opponent?: RawWarClan;
  reason?: string;
}

export interface RawCwlGroup {
  state?: string;
  season?: string;
  rounds?: Array<{ warTags?: string[] }>;
}

export interface RawRaidMember {
  tag: string;
  name: string;
  attacks?: number;
  attackLimit?: number;
  bonusAttackLimit?: number;
  capitalResourcesLooted?: number;
}

export interface RawRaidDistrictLog {
  id?: number;
  name?: string;
  districtHallLevel?: number;
  destructionPercent?: number;
  stars?: number;
  attackCount?: number;
  totalLooted?: number;
}

export interface RawRaidAttackLogEntry {
  defender?: {
    tag?: string;
    name?: string;
    level?: number;
    badgeUrls?: RawIconUrls;
  };
  attackCount?: number;
  districtCount?: number;
  districtsDestroyed?: number;
  districts?: RawRaidDistrictLog[];
}

export interface RawRaidSeason {
  state?: string;
  startTime?: string;
  endTime?: string;
  capitalTotalLoot?: number;
  raidsCompleted?: number;
  totalAttacks?: number;
  enemyDistrictsDestroyed?: number;
  offensiveReward?: number;
  defensiveReward?: number;
  members?: RawRaidMember[];
  attackLog?: RawRaidAttackLogEntry[];
}

export interface RawWarLogEntry {
  result?: string;
  endTime?: string;
  teamSize?: number;
  attacksPerMember?: number;
  battleModifier?: string;
  clan?: {
    tag?: string;
    name?: string;
    clanLevel?: number;
    stars?: number;
    destructionPercentage?: number;
    attacks?: number;
    badgeUrls?: RawIconUrls;
  };
  opponent?: {
    tag?: string;
    name?: string;
    clanLevel?: number;
    stars?: number;
    destructionPercentage?: number;
    badgeUrls?: RawIconUrls;
  };
}

export interface OnlineEquipment {
  name: string;
  level: number;
  maxLevel: number;
  isEpic: boolean;
}

export interface OnlineHero {
  name: string;
  level: number;
  maxLevel: number;
  village: string;
  equipment: OnlineEquipment[];
}

export interface OnlineUnit {
  name: string;
  level: number;
  maxLevel: number;
  category: string;
}

export interface MaxingCategoryStat {
  currentLevels: number;
  maxLevels: number;
  maxedCount: number;
  totalCount: number;
  pct: number;
}

export interface MaxingSummary {
  overall: MaxingCategoryStat;
  heroes: MaxingCategoryStat;
  equipment: MaxingCategoryStat;
  homeTroops: MaxingCategoryStat;
  spells: MaxingCategoryStat;
  siegeMachines: MaxingCategoryStat;
  pets: MaxingCategoryStat;
  builderBase: MaxingCategoryStat;
}

export interface OnlineAchievement {
  name: string;
  stars: number;
  value: number;
  target: number;
  village: string;
}

export interface OnlineCapitalDistrict {
  name: string;
  level: number;
}

export interface OnlineClanMember {
  tag: string;
  name: string;
  role: string;
  townHallLevel: number;
  trophies: number;
  donations: number;
  donationsReceived: number;
}

export interface OnlineClan {
  tag: string;
  name: string;
  level: number;
  badgeUrl: string | null;
  role: string | null;
  membersCount: number | null;
  warWinStreak: number | null;
  warWins: number | null;
  warLeague: string | null;
  isWarLogPublic: boolean | null;
  capitalHallLevel: number | null;
  capitalLeague: string | null;
  capitalDistricts: OnlineCapitalDistrict[];
  memberRoster: OnlineClanMember[];
}

export interface OnlinePlayer {
  tag: string;
  name: string;
  townHallLevel: number;
  townHallWeaponLevel: number | null;
  builderHallLevel: number | null;
  expLevel: number;
  trophies: number;
  bestTrophies: number;
  builderBaseTrophies: number;
  bestBuilderBaseTrophies: number;
  warStars: number;
  attackWins: number;
  defenseWins: number;
  warPreference: string | null;
  donations: number;
  donationsReceived: number;
  clanCapitalContributions: number;
  leagueTierId: number | null;
  leagueName: string | null;
  leagueIconUrl: string | null;
  builderBaseLeague: string | null;
  legendRank: number | null;
  legendTrophies: number | null;
  legendPrevRank: number | null;
  legendPrevTrophies: number | null;
  legendBestRank: number | null;
  legendBestTrophies: number | null;
  activeSuperTroops: string[];
  achievements: OnlineAchievement[];
  gamesChampionPoints: number;
  clan: OnlineClan | null;
  heroes: OnlineHero[];
  heroEquipment: OnlineEquipment[];
  units: OnlineUnit[];
  maxing: MaxingSummary;
}

export interface OnlineWarAttack {
  defenderTag: string;
  defenderName: string | null;
  defenderTownHall: number | null;
  stars: number;
  destructionPercentage: number;
}

export interface OnlineWarMember {
  tag: string;
  name: string;
  townHallLevel: number;
  mapPosition: number;
  attacksUsed: number;
  attacksTotal: number;
}

export interface OnlineWarEnemyBase {
  tag: string;
  name: string;
  townHallLevel: number;
  mapPosition: number;
  bestStars: number;
  bestDestruction: number;
  defensesCount: number;
}

export interface OnlineCwlStanding {
  tag: string;
  name: string;
  badgeUrl: string | null;
  stars: number;
  destruction: number;
  warsWon: number;
  warsPlayed: number;
  isOurClan: boolean;
}

export interface OnlineCwlMemberStat {
  tag: string;
  name: string;
  townHallLevel: number;
  stars: number;
  destruction: number;
  attacksUsed: number;
  attacksPossible: number;
}

export interface OnlineCwlPlayerRound {
  round: number;
  state: string;
  opponentName: string;
  opponentTag: string | null;
  mapPosition: number;
  attacked: boolean;
  stars: number;
  destruction: number;
  defenderTag: string | null;
  defenderName: string | null;
  defenderTownHall: number | null;
  defenderMapPosition: number | null;
  defenseStars: number | null;
  defenseDestruction: number | null;
  defenseAttackerTownHall: number | null;
}

export interface OnlineCwlPlayerStats {
  tag: string;
  name: string;
  townHallLevel: number;
  rankInClan: number;
  rosterSize: number;
  stars: number;
  destruction: number;
  avgStars: number;
  avgDestruction: number;
  attacksUsed: number;
  attacksPossible: number;
  triples: number;
  twoStars: number;
  oneStars: number;
  zeroStars: number;
  defensesTaken: number;
  defenseStarsConceded: number;
  avgDefenseDestruction: number;
  rounds: OnlineCwlPlayerRound[];
}

export interface OnlineWarSnapshot {
  warType: "regular" | "cwl" | "none";
  state: string;
  cwlRound: number | null;
  battleModifier: string | null;
  teamSize: number;
  attacksPerMember: number;
  preparationStartTime: number | null;
  startTime: number | null;
  endTime: number | null;
  clanName: string | null;
  clanTag: string | null;
  clanBadgeUrl: string | null;
  clanStars: number;
  clanDestruction: number;
  clanAttacksUsed: number;
  opponentName: string | null;
  opponentTag: string | null;
  opponentBadgeUrl: string | null;
  opponentStars: number;
  opponentDestruction: number;
  opponentAttacksUsed: number;
  playerInWar: boolean;
  playerAttacksUsed: number;
  playerAttacksTotal: number;
  playerBestStars: number;
  playerAttacks: OnlineWarAttack[];
  unattackedMembers: OnlineWarMember[];
  opponentMembers: OnlineWarEnemyBase[];
  cwlSeason: string | null;
  cwlStandings: OnlineCwlStanding[];
  cwlBonusCandidates: OnlineCwlMemberStat[];
  cwlPlayerStats?: OnlineCwlPlayerStats | null;
}

export interface OnlineRaidDistrict {
  enemyClanName: string;
  districtName: string;
  hallLevel: number;
  destructionPercent: number;
  attackCount: number;
}

export interface OnlineRaidHistoryItem {
  startTime: number | null;
  endTime: number | null;
  totalLoot: number;
  raidsCompleted: number;
  offensiveReward: number;
  defensiveReward: number;
  playerAttacksUsed: number;
  playerLooted: number;
}

export interface OnlineRaidSnapshot {
  state: "ongoing" | "ended" | "none";
  startTime: number | null;
  endTime: number | null;
  capitalTotalLoot: number;
  raidsCompleted: number;
  totalAttacks: number;
  enemyDistrictsDestroyed: number;
  offensiveReward: number;
  defensiveReward: number;
  playerAttacksUsed: number;
  playerAttacksTotal: number;
  playerAttackLimit: number;
  playerBonusAttackLimit: number;
  playerLooted: number;
  participantsCount: number;
  currentDistricts: OnlineRaidDistrict[];
  recentSeasons: OnlineRaidHistoryItem[];
}

export interface BundleResponse {
  fetchedAt: number;
  player: OnlinePlayer;
  war: OnlineWarSnapshot;
  raid: OnlineRaidSnapshot;
}

export interface UpstreamResult<T> {
  status: number;
  data: T | null;
  errorText?: string;
}
