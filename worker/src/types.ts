export interface WorkerEnv {
  UPSTREAM_BASE_URL?: string;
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
    bestSeason?: RawLegendSeason;
  };
  heroes?: RawHeroItem[];
  heroEquipment?: RawEquipmentItem[];
  troops?: RawUnitItem[];
  spells?: RawUnitItem[];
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
  clanCapital?: { capitalHallLevel?: number };
  badgeUrls?: RawIconUrls;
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
  leagueName: string | null;
  leagueIconUrl: string | null;
  builderBaseLeague: string | null;
  legendRank: number | null;
  legendTrophies: number | null;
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

export interface OnlineWarSnapshot {
  warType: "regular" | "cwl" | "none";
  state: string;
  cwlRound: number | null;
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
