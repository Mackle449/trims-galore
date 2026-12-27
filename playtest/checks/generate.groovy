// Writes the trims_galore_checks datapack for one Minecraft version. Run by checks.gradle; bindings: root, out, mc,
// loader (the project: fabric, forge, neoforge),
// quick (true: one small room with the checks that differ most between loaders, plus modded armor, instead of all below).
// lineup (true, with quick): one long hall to walk through and look at, numbered, nothing to craft.
// The world it builds: a hub (results board, checks that are not world things), one room per check along a corridor,
// and the playtest workshop and shader lab (their own packs, reused as rooms).
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field

// ---- everything that differs between versions. A new version (26.4, 1.20.1) adds a row here. ----
@Field Map VERSIONS = [
	'1.21.1': [mcmeta: [pack_format: 48], textAsString: true, click: 'clickEvent', armorLists: true, spawnAngle: '-90', other: '26.3',
		rules: [doDaylightCycle: false, doWeatherCycle: false, doMobSpawning: false, doPatrolSpawning: false, doTraderSpawning: false,
			doInsomnia: false, doWardenSpawning: false, mobGriefing: false, keepInventory: true, commandBlockOutput: false, spawnRadius: 0]],
	'26.3': [mcmeta: [min_format: 121, max_format: 121], textAsString: false, click: 'click_event', armorLists: false, spawnAngle: '-90 0', other: '1.21.1',
		rules: [advance_time: false, advance_weather: false, spawn_mobs: false, spawn_patrols: false, spawn_wandering_traders: false,
			spawn_phantoms: false, spawn_wardens: false, mob_griefing: false, keep_inventory: true, command_block_output: false, respawn_radius: 0]],
]
// 1.20.1: as 1.21.1, but item data is NBT (stackNbt), "functions" folders, no macros, no Flow or Bolt, and no older
// version to upgrade a world from. Forge has no LambDynamicLights.
VERSIONS['1.20.1'] = VERSIONS['1.21.1'] + [mcmeta: [pack_format: 15], other: '1.21.1', stackNbt: true, functionDir: 'functions',
	macros: false, noPatterns: ['flow', 'bolt'], dropped: ['upgrade'], lightTodo: 'Fabric, LambDyn:']
@Field Map V
@Field Map functions = [:]
@Field List checks = []
ver = VERSIONS[mc]
if (ver == null) {
	throw new IllegalStateException("playtest/checks/generate.groovy has no row for Minecraft ${mc}")
}

// ---- syntax ----
@Field final int Y = -60 // the first air block above a superflat world's ground

def snbt(v) {
	if (v instanceof Map) return '{' + v.collect { k, x -> "\"${k}\":${snbt(x)}" }.join(',') + '}'
	if (v instanceof List) {
		// 1.21.1 lists hold one number type.
		if (v.every { it instanceof Number } && v.any { !(it instanceof Integer) }) return '[' + v.collect { "${it}d" }.join(',') + ']'
		return '[' + v.collect { snbt(it) }.join(',') + ']'
	}
	if (v instanceof Boolean) return v ? '1b' : '0b'
	if (v instanceof Short) return "${v}s"
	if (v instanceof BigDecimal || v instanceof Double) return "${v}d"
	if (v instanceof Number) return v.toString()
	return '"' + v.toString().replace('\\', '\\\\').replace('"', '\\"') + '"'
}

/** A text component as a value inside NBT. */
def text(Object component) {
	snbt(ver.textAsString ? JsonOutput.toJson(component) : component)
}

def itemName(Map component) {
	ver.textAsString ? JsonOutput.toJson(component) : component
}

/** A stack's components as 1.20.1 item NBT: vanilla's under their tag names, ours under their own ids, as the game writes them. */
def tag(Map components) {
	def out = [:]
	components.each { k, v ->
		if (k == 'minecraft:trim') out.Trim = v
		else if (k == 'minecraft:enchantments') out.Enchantments = v.collect { id, level -> [id: id, lvl: level as Short] }
		else if (k == 'minecraft:dyed_color') out.display = [color: v]
		else if (k == 'trimsgalore:trim') out[k] = v.findAll { it.key != 'glow' || it.value } // the game leaves an off glow out
		else if (k == 'trimsgalore:dust') out[k] = v.toSorted { it.material } // stacking compares NBT: the codec's order
		else if (k != 'minecraft:item_name') out[k] = v // a tuned dust names itself on 1.20.1
	}
	return out
}

/** One stack inside NBT. */
def stack(Map s) {
	if (ver.stackNbt) {
		return "id:\"${s.id}\",Count:${s.count ?: 1}b" + (s.components ? ",tag:${snbt(tag(s.components))}" : '')
	}
	def out = "id:\"${s.id}\",count:${s.count ?: 1}"
	if (s.components) out += ",components:${snbt(s.components)}"
	return out
}

/** One stack as a command argument (give, item replace). */
def arg(Map s) {
	if (ver.stackNbt) {
		return s.id + (s.components ? snbt(tag(s.components)) : '') + (s.count && s.count > 1 ? " ${s.count}" : '')
	}
	def comps = s.components ? '[' + s.components.collect { k, v -> "${k}=${snbt(v)}" }.join(',') + ']' : ''
	return "${s.id}${comps}" + (s.count && s.count > 1 ? " ${s.count}" : '')
}

def item(String id, int count = 1, Map components = null) {
	[id: id.contains(':') ? id : "minecraft:${id}".toString(), count: count, components: components]
}

/** Entity NBT for worn and held items; keys head, chest, legs, feet, mainhand, offhand. */
def equipment(Map e) {
	def one = { String slot -> e[slot] ? "{${stack(e[slot])}}" : '{}' }
	if (ver.armorLists) {
		return "ArmorItems:[${['feet', 'legs', 'chest', 'head'].collect(one).join(',')}],HandItems:[${one('mainhand')},${one('offhand')}]"
	}
	return 'equipment:{' + e.findAll { it.value }.collect { slot, s -> "${slot}:{${stack(s)}}" }.join(',') + '}' // a set may miss a piece
}

// ---- items ----
def trim(Map o = [:]) {
	def t = [pattern: 'minecraft:coast', palette: [type: 'ref', id: "minecraft:trim/${o.material ?: 'gold'}".toString()], glow: o.glow ?: false]
	if (o.style) t.style = "trimsgalore:${o.style}".toString()
	if (o.params) t.style_params = o.params
	return ['trimsgalore:trim': t]
}

def armor(String tier, Map components) {
	[head: item("${tier}_helmet", 1, components), chest: item("${tier}_chestplate", 1, components),
		legs: item("${tier}_leggings", 1, components), feet: item("${tier}_boots", 1, components)]
}

/** A colored dust: one or two materials. */
def dust(List<String> materials, Map o = [:]) {
	int weight = 840.intdiv(materials.size())
	def c = ['trimsgalore:dust': materials.collect { [material: "minecraft:${it}".toString(), weight: weight] }]
	if (o.style) c['trimsgalore:style'] = "trimsgalore:${o.style}".toString()
	else if (o.glow) c['trimsgalore:style'] = [glow: true]
	return item('trimsgalore:trimming_dust', o.count ?: 16, c)
}

/** A style's data file, as the mod ships it. */
def styleData(String style) {
	new JsonSlurper().parse(new File(root, "common/src/main/resources/data/trimsgalore/trimsgalore/trim_style/${style}.json"))
}

/** The item the mortar takes for a style: 1.21.1 writes {"item": id}, 26.3 the id itself. */
def additiveOf(String style) {
	def additive = styleData(style).additive
	additive instanceof Map ? additive.item : additive
}

/** A tuned dust with the colors and settings the mortar's gem recipe writes for this style, read from the mod's data. */
def gemDust(String style, int count = 16) {
	def data = styleData(style)
	item('trimsgalore:trimming_dust', count, ['trimsgalore:style': "trimsgalore:${style}".toString(), 'trimsgalore:tuned': data.gem_dust,
		'minecraft:item_name': itemName([translate: 'item.trimsgalore.tuned_dust'])])
}

@Field final List STYLES = ['pulsing', 'twinkling', 'magmatic', 'gateway', 'voided', 'echoing', 'slime']
@Field final Map STYLE_NAMES = [pulsing: 'Pulsing', twinkling: 'Twinkling', magmatic: 'Magmatic', gateway: 'Gateway', voided: 'Voided',
	echoing: 'Echoing', slime: 'Oozing']
@Field final Map STYLE_MATERIALS = [pulsing: 'gold', twinkling: 'lapis', magmatic: 'redstone', gateway: 'diamond', voided: 'diamond',
	echoing: 'amethyst', slime: 'emerald']
@Field final List PATTERNS = ['sentry', 'dune', 'coast', 'wild', 'ward', 'eye', 'vex', 'tide', 'snout', 'rib', 'spire', 'silence', 'raiser',
	'host', 'shaper', 'wayfinder', 'flow', 'bolt']
PATTERNS.removeAll(ver.noPatterns ?: [])

def templates() {
	PATTERNS.collect { item("${it}_armor_trim_smithing_template", 16) }
}

def materials() {
	['amethyst_shard', 'copper_ingot', 'diamond', 'emerald', 'gold_ingot', 'iron_ingot', 'lapis_lazuli', 'netherite_ingot', 'quartz',
		'redstone', 'coal', 'charcoal'].collect { item(it, 64) }
}

def additives() {
	['echo_shard', 'nether_star', 'magma_cream', 'blaze_powder', 'slime_ball', 'glowstone_dust', 'dragon_breath', 'glow_ink_sac',
		'trimsgalore:stylish_gem', 'trimsgalore:trim_shards'].collect { item(it, 64) }
}

/** A drawn trim: the dev scene's cross, band and stripes, packed as TrimDesign writes it (two 64x32 layers, 4 bits a cell). */
def drawnTrim() {
	byte[] packed = new byte[2048]
	def draw = { int layer, int x, int y ->
		int i = y * 64 + x, at = layer * 1024 + i.intdiv(2)
		packed[at] = (byte) (packed[at] | (1 << (i % 2 * 4)))
	}
	(0..7).each { draw(0, 20 + it, 21 + it); draw(0, 27 - it, 21 + it); draw(0, 8 + it, 11) }
	(20..31).each { draw(0, 5, it); draw(1, 6, it) }
	def deflater = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION)
	deflater.setInput(packed)
	deflater.finish()
	byte[] out = new byte[4096]
	int length = deflater.deflate(out)
	def cells = java.util.Arrays.copyOf(out, length).encodeBase64().toString()
	return ['trimsgalore:trim': [pattern: [design: [name: 'scene', cells: cells]], palette: [type: 'ref', id: 'minecraft:trim/gold'], glow: false]]
}

// ---- text that must fit a sign: two lines of what to do, two of what should happen ----
def width(String s) {
	def narrow = ['i': 2, 'l': 3, 't': 4, 'f': 5, 'k': 5, 'I': 4, ' ': 4, '.': 2, ',': 2, ':': 2, ';': 2, '!': 2, '|': 2, '(': 4, ')': 4]
	s.toList().sum(0) { narrow[it] ?: 6 }
}

def signNbt(List lines, String color = 'black') {
	lines.each { if (width(it) > 90) throw new IllegalStateException("sign line too wide (${width(it)}px of 90): ${it}") }
	def padded = (lines + ['', '', '', '']).take(4)
	def messages = padded.withIndex().collect { line, i -> text([text: line, color: i > 1 && color == 'expect' ? 'dark_blue' : 'black']) }
	return "{is_waxed:1b,front_text:{messages:[${messages.join(',')}]}}"
}

// ---- world building ----
def set(List out, int x, int y, int z, String block) {
	out << "setblock ${x} ${y} ${z} ${block}".toString()
}

def fill(List out, int x1, int y1, int z1, int x2, int y2, int z2, String block) {
	out << "fill ${x1} ${y1} ${z1} ${x2} ${y2} ${z2} ${block}".toString()
}

def facing(int look) {
	look == 1 ? 'north' : 'south'
}

def sign(List out, int x, int y, int z, String face, List lines, String color = 'black') {
	set(out, x, y, z, "minecraft:birch_wall_sign[facing=${face}]${signNbt(lines, color)}")
}

/** A button on the wall block at (x, y, z) whose press runs {@code function}; the player stands on the -look side. */
def button(List out, int x, int y, int z, int look, String block, String function) {
	set(out, x, y, z, block)
	set(out, x, y, z + look, "minecraft:command_block{Command:\"function ${function}\"}")
	set(out, x, y, z - look, "minecraft:stone_button[face=wall,facing=${facing(look)}]")
}

/** One check on a wall running along x: name, what to do and see, Pass, Fail and an optional setup button. */
def station(List out, Map c) {
	int x = c.x, z = c.z, look = c.look, front = z - look
	set(out, x, Y + 2, z, 'minecraft:white_concrete')
	sign(out, x, Y + 2, front, facing(look), ["${c.n}".toString()] + c.name)
	set(out, x, Y + 1, z, 'minecraft:white_concrete')
	sign(out, x, Y + 1, front, facing(look), (c.todo + ['', '']).take(2) + c.see, 'expect')
	// Facing the wall, +look is on your left.
	[[x + look, 'lime_concrete', 'pass', 'PASS'], [x - look, 'red_concrete', 'fail', 'FAIL']].each { bx, color, verdict, label ->
		button(out, bx, Y + 1, z, look, "minecraft:${color}", "checks:${verdict}/${c.id}")
		set(out, bx, Y + 2, z, "minecraft:${color}")
		sign(out, bx, Y + 2, front, facing(look), ['', label])
	}
	if (c.setup) {
		button(out, x, Y, z, look, 'minecraft:light_blue_concrete', "checks:setup/${c.id}")
		functions["setup/${c.id}".toString()] = c.setup
	}
}

def chest(List out, int x, int z, String face, List items) {
	def slots = items.withIndex().collect { s, i -> "{Slot:${i}b,${stack(s)}}" }.join(',')
	set(out, x, Y, z, "minecraft:chest[facing=${face}]{Items:[${slots}]}")
}

def stand(List out, double x, double z, float yaw, Map worn, String tag, boolean arms = false) {
	out << "summon minecraft:armor_stand ${x} ${Y} ${z} {Tags:[\"checks\",\"${tag}\"],Rotation:[${yaw}f,0f],ShowArms:${arms ? '1b' : '0b'},NoBasePlate:1b,Invulnerable:1b,${equipment(worn)}}".toString()
}

def frame(List out, int x, int z, Map content, String tag) {
	out << "summon minecraft:item_frame ${x} ${Y} ${z} {Tags:[\"checks\",\"${tag}\"],Facing:1b,Fixed:1b,TileX:${x},TileY:${Y},TileZ:${z},block_pos:[I;${x},${Y},${z}],Pos:[${x + 0.5d}d,${Y + 0.5d}d,${z + 0.5d}d],Item:{${stack(content)}}}".toString()
}

def label(List out, double x, double y, double z, String words, String tag) {
	out << "summon minecraft:text_display ${x} ${y} ${z} {Tags:[\"checks\",\"${tag}\"],billboard:\"center\",alignment:\"center\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[0.6f,0.6f,0.6f]},brightness:{block:15,sky:15},text:${text([text: words])}}".toString()
}

def give(Map s) { "give @p ${arg(s)}".toString() }

def wear(String tier, Map components) {
	armor(tier, components).collect { slot, s -> "item replace entity @p armor.${slot} with ${arg(s)}".toString() }
}

// ---- the checks, in checklist order. todo/see: at most two sign lines each; setup: commands of the blue button. ----
def check(String id, List name, List todo, List see, List setup = null) {
	assert name.size() <= 3 && todo.size() <= 2 && see.size() <= 2 : id
	[id: id, name: name, todo: todo, see: see, setup: setup]
}

// Rooms: side -1 = north of the corridor, 1 = south. fill(room) places what is inside; room.at(u, v) is a position
// u blocks from the left and v from the door wall, as seen walking in.
def rooms = []

rooms << [id: 'mortar', title: 'Mortar', side: -1, mode: 'survival', checks: [
	check('mortar_fill', ['Grind'], ['Put items in,', 'then grind'], ['Items sink,', 'specks, sound']),
	check('mortar_spam', ['Spam click'], ['Spam-click', 'while filling'], ['It grinds, no', 'item is added']),
	check('mortar_sneak', ['Take out'], ['Fill, then', 'sneak-click'], ['Last item', 'comes back']),
	check('mortar_break', ['Break full'], ['Fill it, then', 'break it'], ['Everything', 'drops']),
	check('mortar_gem', ['Gem grind'], ['Grind a gem', '+ Oozing dust'], ['Dust with all', 'new colors'],
		[give(item('trimsgalore:stylish_gem', 8)), give(dust(['gold'], [style: 'slime', count: 8]))]),
] + STYLES.collect { style ->
	// Revoked first, so the advancement pops up again on a second try.
	check("gem_${style}", [STYLE_NAMES[style], 'advancement'], ['Blue: grind', 'both items'], ['A dust and an', 'advancement'],
		["advancement revoke @p only trimsgalore:gem_${style}".toString(), give(item(additiveOf(style))),
			give(item('trimsgalore:stylish_gem'))])
}, fill: { r ->
	[3, 7].each { u -> set(r.out, r.x(u), Y, r.z(4), 'trimsgalore:mortar_and_pestle') }
	chest(r.out, r.x(11), r.z(4), r.back, materials())
	label(r.out, r.x(11) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Materials', r.tag)
	chest(r.out, r.x(13), r.z(4), r.back, additives())
	label(r.out, r.x(13) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Additives', r.tag)
}]

def mixed = dust(['gold', 'diamond'])
rooms << [id: 'smithing', title: 'Smithing and armor', side: 1, mode: 'creative', checks: [
	check('smith_mixed', ['Mixed dust'], ['Smith armor', 'with mix dust'], ['Trim has the', 'mixed color'],
		[give(mixed), give(item('iron_chestplate')), give(item('coast_armor_trim_smithing_template'))]),
	check('smith_views', ['All views'], ['Wear it: F5,', 'bag, frame'], ['Same color', 'everywhere']),
	check('armor_leather', ['Dyed', 'leather'], ['Look at the', 'leather one'], ['Dye and trim', 'both right']),
	check('armor_enchant', ['Enchanted'], ['Look at the', 'enchanted one'], ['Glint on top,', 'trim stays']),
	check('armor_netherite', ['Netherite'], ['Look at the', 'netherite one'], ['Trim is clear', 'to see']),
	check('armor_iron', ['Iron on iron'], ['Look at the', 'iron one'], ['Darker trim,', 'still visible']),
	check('armor_mob', ['Mob'], ['Look at the', 'zombie'], ['Trim follows', 'its body']),
	check('armor_flicker', ['No flicker'], ['Hold the chest,', 'then F5'], ['No flicker as', 'it turns'],
		[give(item('diamond_chestplate', 1, ['minecraft:enchantments': ['minecraft:protection': 4]] + trim(material: 'redstone', style: 'pulsing')))]),
], fill: { r ->
	def gallery = [
		['Dyed leather', armor('leather', ['minecraft:dyed_color': 3368652] + trim())],
		['Enchanted', armor('diamond', ['minecraft:enchantments': ['minecraft:protection': 4]] + trim(material: 'redstone'))],
		['Netherite', armor('netherite', trim())],
		['Iron on iron', armor('iron', trim(material: 'iron'))]]
	gallery.eachWithIndex { g, i ->
		int u = 4 + 4 * i
		stand(r.out, r.x(u) + 0.5d, r.z(5) + 0.5d, r.yaw, g[1], r.tag)
		label(r.out, r.x(u) + 0.5d, Y + 2.4d, r.z(5) + 0.5d, g[0], r.tag)
	}
	r.out << "summon minecraft:husk ${r.x(20) + 0.5d} ${Y} ${r.z(5) + 0.5d} {Tags:[\"checks\",\"${r.tag}\"],Rotation:[${r.yaw}f,0f],NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b,${equipment(armor('golden', trim(material: 'diamond')))}}".toString()
	label(r.out, r.x(20) + 0.5d, Y + 2.4d, r.z(5) + 0.5d, 'Zombie', r.tag)
	set(r.out, r.x(2), Y, r.z(3), 'minecraft:smithing_table')
	chest(r.out, r.x(6), r.z(3), r.back, templates())
	label(r.out, r.x(6) + 0.5d, Y + 1.3d, r.z(3) + 0.5d, 'Templates', r.tag)
	chest(r.out, r.x(8), r.z(3), r.back, [mixed, dust(['emerald'], [glow: true]), dust(['amethyst'], [style: 'pulsing'])])
	label(r.out, r.x(8) + 0.5d, Y + 1.3d, r.z(3) + 0.5d, 'Dusts', r.tag)
	chest(r.out, r.x(10), r.z(3), r.back, ['iron', 'leather', 'netherite'].collectMany { armor(it, null).values() as List })
	label(r.out, r.x(10) + 0.5d, Y + 1.3d, r.z(3) + 0.5d, 'Armor', r.tag)
}]

def styleChecks = []
[pulsing: [['Slow steady', 'pulse of light']], twinkling: [['Little glints', 'that sparkle']], magmatic: [['Flowing lava', 'in the trim']],
	gateway: [['Moving portal', 'in the trim']], voided: [['Stars drift in', 'a black void']], echoing: [['Trim breathes,', 'specks glow']],
	slime: [['Colors ooze', 'downward']]].each { style, see ->
	styleChecks << check("style_${style}", [STYLE_NAMES[style]], ['Watch it worn,', 'held, dropped'], see[0],
		wear('netherite', trim(material: STYLE_MATERIALS[style], style: style)) + [give(dust([STYLE_MATERIALS[style]], [style: style]))])
}
rooms << [id: 'styles', title: 'Style hall', side: -1, mode: 'creative', depth: 13, checks: styleChecks + [
	check('style_glow', ['Glow'], ['Press blue:', 'lights go out'], ['Glow sets stay', 'bright'], null),
	check('voided_menu', ['Voided in', 'menus'], ['Wear Voided,', 'open advances'], ['Stars keep', 'drifting'],
		wear('netherite', trim(style: 'voided'))),
	check('voided_reload', ['Voided', 'reload'], ['Press F3 + T,', 'look again'], ['Voided still', 'draws']),
	check('voided_bag', ['Voided in', 'inventory'], ['Move mouse', 'round yourself'], ['Stars on every', 'side']),
	check('voided_enchant', ['Voided', 'enchanted'], ['Wear and hold', 'this chest'], ['Glint shows on', 'it and icon'],
		["item replace entity @p armor.chest with ${arg(item('netherite_chestplate', 1, ['minecraft:enchantments': ['minecraft:protection': 4]] + trim(style: 'voided')))}".toString(),
			give(item('netherite_chestplate', 1, ['minecraft:enchantments': ['minecraft:protection': 4]] + trim(style: 'voided')))]),
], fill: { r ->
	STYLES.eachWithIndex { style, i ->
		int u = 2 + 4 * i
		[false, true].each { glow ->
			int at = u + (glow ? 2 : 0)
			def look = trim(material: STYLE_MATERIALS[style], style: style, glow: glow)
			def chestplate = item('netherite_chestplate', 1, look)
			def held = dust([STYLE_MATERIALS[style]], [style: style, count: 1])
			stand(r.out, r.x(at) + 0.5d, r.z(5) + 0.5d, r.yaw, armor('netherite', look) +
				[mainhand: glow ? chestplate : held], r.tag, true)
			frame(r.out, r.x(at), r.z(3), glow ? held : chestplate, r.tag)
		}
		label(r.out, r.x(u + 1) + 0.5d, Y + 2.4d, r.z(5) + 0.5d, "${STYLE_NAMES[style]}: plain | glow", r.tag)
	}
}]
// The glow check's button: the ceiling lights of this room go out until Reset.
def lightsOut = rooms.last().checks.find { it.id == 'style_glow' }

rooms << [id: 'tuner', title: 'Dust Tuner', side: 1, mode: 'survival', checks: [
	check('tuner_color', ['Colors'], ['Drag colors,', 'type a hex'], ['Color changes', 'at once']),
	check('tuner_swatch', ['Swatches'], ['Click, double', 'click shades'], ['Picks a shade,', 'then pins it']),
	check('tuner_advanced', ['Advanced'], ['Advanced: drag', 'dots, sliders'], ['Preview follows,', '2 clicks delete']),
	check('tuner_load', ['Load'], ['Open Load,', 'scroll, pick'], ['It loads, tips', 'are on top']),
	check('tuner_craft', ['Craft'], ['Fill Needs', '(shift-click)'], ['Craft gives', 'the dust']),
	check('tuner_modify', ['Modify'], ['Put dust back,', 'change, Modify'], ['Only new items', 'are used up']),
	check('tuner_reopen', ['Reopen'], ['Close tuner,', 'open it again'], ['Same design', 'still there']),
	check('tuner_3d', ['3D view'], ['3D On: drag,', 'scroll, Walk'], ['Turns, zooms,', 'walks, Reset']),
	check('tuner_gem', ['Gem dust'], ['Load Twinkling', 'from the chest'], ['Its colors and', 'sparkles show']),
	check('tuner_voidback', ['Voided', 'background'], ['Voided: change', 'background'], ['Preview follows', 'each choice']),
], fill: { r ->
	set(r.out, r.x(6), Y, r.z(4), 'trimsgalore:dust_tuner')
	chest(r.out, r.x(9), r.z(4), r.back, materials())
	label(r.out, r.x(9) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Materials', r.tag)
	chest(r.out, r.x(11), r.z(4), r.back, additives())
	label(r.out, r.x(11) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Additives', r.tag)
	chest(r.out, r.x(13), r.z(4), r.back, STYLES.collect { gemDust(it) } + [dust(['gold', 'redstone'])])
	label(r.out, r.x(13) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Gem dusts', r.tag)
}]

rooms << [id: 'station', title: 'Station and journal', side: -1, mode: 'survival', checks: [
	check('station_draw', ['Draw'], ['Draw and erase', 'on the net'], ['Model shows', 'it live']),
	check('station_undo', ['Undo'], ['Ctrl+Z, Ctrl+Y,', 'Ctrl+Shift+Z'], ['Strokes undo', 'and redo']),
	check('station_keys', ['Keys'], ['Esc on popup.', 'Type e in name'], ['Popup shuts,', 'screen stays']),
	check('station_3d', ['3D and tips'], ['3D: drag, walk.', 'Open picker'], ['Model moves,', 'tips show']),
	check('station_write', ['Write'], ['Write on a', 'blank template'], ['New one in', 'your offhand']),
	check('station_voided', ['Voided', 'preview'], ['Preview Voided', 'here and in book'], ['Stars show in', 'both previews']),
	check('journal_save', ['Save'], ['Save a dust', 'and a design'], ['Both listed in', 'the journal']),
	check('journal_rename', ['Rename'], ['Rename: Enter.', 'Again: Esc'], ['Enter keeps,', 'Esc cancels']),
	check('journal_delete', ['Delete'], ['Delete one,', 'reopen book'], ['It stays', 'deleted']),
	check('journal_load', ['Load saved'], ['In the tuner,', 'load a save'], ['Same colors', 'and style']),
	check('journal_code', ['Codes'], ['Copy code,', 'delete, Paste'], ['The dust is', 'back']),
	check('journal_pages', ['Pages'], ['Turn pages,', 'hover recipes'], ['Arrows work,', 'tips show']),
	check('journal_close', ['Close'], ['Press the', 'inventory key'], ['Book closes']),
], fill: { r ->
	set(r.out, r.x(5), Y, r.z(4), 'trimsgalore:trimming_station')
	set(r.out, r.x(8), Y, r.z(4), 'trimsgalore:dust_tuner')
	chest(r.out, r.x(12), r.z(4), r.back, [item('trimsgalore:trimming_journal'), item('trimsgalore:blank_trim_template', 64),
		dust(['gold', 'diamond']), dust(['amethyst'], [style: 'voided']), gemDust('pulsing')])
	label(r.out, r.x(12) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Journal', r.tag)
	chest(r.out, r.x(14), r.z(4), r.back, materials())
	label(r.out, r.x(14) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Materials', r.tag)
}]

def trimmed = item('iron_chestplate', 1, ['minecraft:trim': [pattern: 'minecraft:coast', material: 'minecraft:gold']])
rooms << [id: 'grindstone', title: 'Grindstone', side: 1, mode: 'survival', checks: [
	check('grind_strip', ['Strip'], ['Grind trimmed', 'armor'], ['Trim gone, you', 'get shards'], [give(trimmed)]),
	check('grind_hint', ['Hint'], ['Put trimmed', 'armor in'], ['A hint line', 'shows'], [give(trimmed)]),
	check('grind_template', ['Template'], ['Grind one', 'template'], ['You get', 'shards'],
		[give(item('coast_armor_trim_smithing_template', 4))]),
	check('grind_enchanted', ['Enchanted'], ['Grind this', 'enchanted one'], ['Trim stays,', 'no shards'],
		[give(item('iron_chestplate', 1, ['minecraft:enchantments': ['minecraft:protection': 1], 'minecraft:trim': trimmed.components['minecraft:trim']]))]),
], fill: { r ->
	set(r.out, r.x(5), Y, r.z(4), 'minecraft:grindstone[face=floor]')
	chest(r.out, r.x(9), r.z(4), r.back, [item('iron_chestplate', 1, trimmed.components), item('iron_boots', 1, trim()),
		item('coast_armor_trim_smithing_template', 16)])
	label(r.out, r.x(9) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Grind me', r.tag)
}]

rooms << [id: 'echo', title: 'Echoing range', side: -1, mode: 'survival', checks: [
	check('echo_sound', ['Sound'], ['Wear set, hit', 'note blocks'], ['Blooms spread,', 'echo sounds'],
		wear('netherite', trim(material: 'amethyst', style: 'echoing'))),
	check('echo_hit', ['Hitting'], ['Hit the', 'zombie'], ['Blooms on your', 'hitting side']),
	check('echo_hurt', ['Hurt'], ['Step on the', 'red plate'], ['A bloom where', 'you are hit']),
	check('echo_move', ['Moving'], ['Walk, jump,', 'place blocks'], ['Blooms come', 'from the spot'],
		[give(item('stone', 64))]),
], fill: { r ->
	[3, 4, 5].each { u -> set(r.out, r.x(u), Y, r.z(4), 'minecraft:note_block') }
	r.out << "summon minecraft:husk ${r.x(18) + 0.5d} ${Y} ${r.z(4) + 0.5d} {Tags:[\"checks\",\"${r.tag}\"],Rotation:[${r.yaw}f,0f],NoAI:1b,Silent:1b,PersistenceRequired:1b,${ver.stackNbt ? 'ActiveEffects:[{Id:11,Amplifier:4b,Duration:-1}]' : 'active_effects:[{id:\"minecraft:resistance\",amplifier:4b,duration:-1}]'}}".toString()
	label(r.out, r.x(18) + 0.5d, Y + 2.3d, r.z(4) + 0.5d, 'Hit me', r.tag)
	set(r.out, r.x(13), Y - 2, r.z(4), "minecraft:command_block{Command:\"damage @p 1 minecraft:generic at ${r.x(14)} ${Y + 1} ${r.z(4)}\"}")
	set(r.out, r.x(13), Y - 1, r.z(4), 'minecraft:red_concrete')
	set(r.out, r.x(13), Y, r.z(4), 'minecraft:stone_pressure_plate')
}]

rooms << [id: 'crowd', title: 'Crowd room', side: -1, mode: 'creative', depth: 15, width: 21, checks: [
	check('crowd', ['Crowd'], ['Blue: 10 more.', 'To 100, F3'], ['Smooth, no big', 'frame drop'], ['function checks:crowd_add']),
], fill: { r ->
	r.out << 'scoreboard players set #crowd checks 0'
	(0..9).each { row ->
		def stands = []
		(0..9).each { i ->
			def style = STYLES[(row + i) % STYLES.size()]
			stand(stands, r.x(1 + 2 * i) + 0.5d, r.z(2 + row) + 0.5d, r.yaw, armor('netherite', trim(style: style, glow: (row + i) % 2 == 0)), r.tag)
		}
		functions["crowd/${row + 1}".toString()] = stands
	}
	functions['crowd_add'] = ['scoreboard players add #crowd checks 1'] + (1..10).collect {
		"execute if score #crowd checks matches ${it} run function checks:crowd/${it}".toString()
	}
}]

def next = ['scoreboard players add #template checks 1'] + PATTERNS.withIndex().collect { p, i ->
	"execute if score #template checks matches ${i + 1} run give @p minecraft:${p}_armor_trim_smithing_template".toString()
}
rooms << [id: 'progression', title: 'Progression', side: 1, mode: 'survival', checks: [
	check('progress_start', ['Fresh start'], ['Blue: forget,', 'open journal'], ['Most pages', 'are locked'],
		['trimsgalore knowledge reset @p', 'scoreboard players set #template checks 0', 'clear @p', give(item('trimsgalore:trimming_journal'))]),
	check('progress_unlock', ['Unlocking'], ['Blue: one more', 'template'], ['Pages and', 'blocks open up'], next),
	check('progress_advance', ['Advances'], ['Open your', 'advancements'], ['Our tab fills', 'in order']),
], fill: { r ->
	set(r.out, r.x(4), Y, r.z(4), 'trimsgalore:mortar_and_pestle')
	set(r.out, r.x(7), Y, r.z(4), 'trimsgalore:dust_tuner')
	set(r.out, r.x(10), Y, r.z(4), 'trimsgalore:trimming_station')
	chest(r.out, r.x(12), r.z(4), r.back, materials() + additives())
	label(r.out, r.x(12) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Supplies', r.tag)
}]

rooms << [id: 'config', title: 'Config room', side: -1, mode: 'creative', checks: [
	check('config_animate', ['Animation'], ['Config: turn', 'animation off'], ['Styles hold', 'still']),
	check('config_overlays', ['Overlays'], ['Sparkles and', 'blooms off'], ['Those overlays', 'are gone']),
	check('config_voided', ['Voided off'], ['Voided effect', 'off'], ['Voided is just', 'plain colors']),
	check('config_icons', ['Icons off'], ['Armor icon', 'trims off'], ['Icons show no', 'trim']),
	check('config_glow', ['Glow off'], ['Allow glow off,', 'restart'], ['No glow, sacs', 'do not grind']),
	check('config_knowledge', ['No locks'], ['Knowledge off,', 'restart'], ['All is open', 'from the start']),
	check('config_grind', ['No strip'], ['Grind strips', 'off, restart'], ['Grindstone is', 'like vanilla']),
	check('config_obsidian', ['Obsidian'], ['Plain obsidian', 'on, restart'], ['Recipes take', 'obsidian']),
	check('config_easier', ['Easier', 'recipes'], ['Blue: easier', 'recipes, craft'], ['1 of each item', 'is enough'],
		['gamerule trimsgalore:easier_recipes true']),
], fill: { r ->
	set(r.out, r.x(3), Y, r.z(4), 'trimsgalore:mortar_and_pestle')
	set(r.out, r.x(5), Y, r.z(4), 'trimsgalore:dust_tuner')
	set(r.out, r.x(7), Y, r.z(4), 'minecraft:grindstone[face=floor]')
	chest(r.out, r.x(9), r.z(4), r.back, materials() + additives())
	label(r.out, r.x(9) + 0.5d, Y + 1.3d, r.z(4) + 0.5d, 'Supplies', r.tag)
	['twinkling', 'voided', 'echoing'].eachWithIndex { style, i ->
		stand(r.out, r.x(11 + 2 * i) + 0.5d, r.z(5) + 0.5d, r.yaw, armor('netherite', trim(style: style, glow: true)), r.tag)
	}
	r.out << 'gamerule trimsgalore:easier_recipes false'
}]

def workshop = [id: 'workshop', title: 'Workshop (all items)', side: 1, mode: 'creative', checks: []]

def labChecks = [
	check('shader_glow', ['Night glow'], ['Pack on, press', 'Midnight'], ['Glow, lava and', 'portal shine']),
	check('shader_voided', ['Voided', 'shaders'], ['Pack on: walk', 'round Voided'], ['Stars stay put,', 'no flicker']),
	check('shader_toggle', ['Toggle'], ['Voided on: pack', 'off, on, F3+T'], ['It comes back,', 'never black'],
		wear('netherite', trim(style: 'voided'))),
	check('shader_third', ['Third person'], ['Wear one, F5,', 'walk around'], ['No piece loses', 'its trim'],
		wear('netherite', trim(style: 'magmatic', glow: true))),
	check('shader_items', ['Items'], ['Hold, drop,', 'frame, rejoin'], ['Both keep trim,', 'glint is right'],
		[give(item('netherite_chestplate', 1, trim(style: 'gateway'))),
			give(item('netherite_chestplate', 1, ['minecraft:enchantments': ['minecraft:protection': 4]] + trim(style: 'magmatic'))),
			give(item('item_frame', 4))]),
	check('shader_light', ['Moving light'], [ver.lightTodo ?: 'With LambDyn:', 'walk at night'], ['Glow armor', 'lights ground'],
		wear('netherite', trim(glow: true))),
	check('shader_anchor', ['Voided on', 'armor'], ['Blue, F5,', 'walk about'], ['Stars ride', 'on the armor'],
		wear('netherite', trim(style: 'voided', params: [anchor: 'armor']))),
]

// ---- the checks that are not world things: on the hub's walls. ----
def otherCode = 'tgd1:ePnnjVYm0-VG8un+zxv-X0z7sijyeX7gEVezPh2PaHl+I2F7RnaozxjYuRAhysgGCWdWcMgxMTCxgMKVkQUkx4Mc3IwsoFjjQQ5xBoYGVqh2BgYmVnAEAE0AANvzMNQ'
def hubChecks = [
	check('real_jar', ['Real jar'], ['Real launcher,', 'new world'], ['Starts with no', 'errors']),
	check('rejoin', ['Rejoin'], ['Quit and join', 'again'], ['Items, journal', 'all kept']),
	check('gui_scale', ['GUI scale'], ['Scale 2, 3, 4,', 'small window'], ['Screens fit,', 'nothing cut']),
	check('config_menu', ['Mods menu'], ['Mods menu, our', 'config button'], ['Our config', 'screen opens']),
	check('jei', ['JEI'], ['JEI: R and U', 'on our items'], ['Pages open,', 'none twice']),
	check('rei', ['REI'], ['REI: page the', 'mortar tab'], ['Choices take', 'turns']),
	check('emi', ['EMI'], ['EMI: favorite', 'a dust'], ['Icon shows,', 'click opens']),
	check('tooltips', ['Jade, WTHIT'], ['Look at a full', 'mortar'], ['Contents are', 'listed']),
	check('multiplayer', ['Multiplayer'], ['Friend joins', 'by Essential'], ['They see trims', 'and journal']),
	check('move_loader', ['Move', 'loader'], ['Move world to', 'other loader'], ['Journal and', 'unlocks kept']),
	check('share_code', ['Share code'], ['Blue: copy a', "${ver.other} code".toString(), ], ['Journal Paste', 'gives the dust'],
		["tellraw @p ${JsonOutput.toJson([text: "[Click to copy the ${ver.other} code]".toString(), color: 'yellow', underlined: true, (ver.click): [action: 'copy_to_clipboard', value: otherCode]])}".toString()]),
	check('modpack', ['Modpack'], ['Play in your', 'usual pack'], ['No crash, trims', 'look right']),
	check('upgrade', ['Upgrade'], ['Open a 1.21.1', 'world on 26.3'], ['Journal, names,', 'rules are kept']),
]

hubChecks.removeAll { it.id in (ver.dropped ?: []) }

// ---- the quick world: one room, no hub, corridor or lab ----
/** Other mods' sets, two rows: label to ids (head, chest, legs, feet). Only in NBT, read when the command runs: the pack loads without the mods. */
def fullSet = { String base -> ['helmet', 'chestplate', 'leggings', 'boots'].collect { "${base}_${it}".toString() } }
def MODDED = [
	['bone', 'divine', 'heavy', 'prismarine', 'robe', 'slime', 'steampunk', 'warrior', 'wither', 'wooden']
		.collectEntries { [(it.capitalize()): fullSet("immersive_armors:${it}")] },
	['cloggrum', 'froststeel', 'utherium'].collectEntries { [(it.capitalize()): fullSet("undergarden:${it}")] } +
		['ignitium', 'cursium'].collectEntries { [(it.capitalize()): fullSet("cataclysm:${it}")] } +
		['resonarium', 'warden'].collectEntries { [(it.capitalize()): fullSet("deeperdarker:${it}")] } +
		[Ancient: ['undergarden:ancient_helmet', 'undergarden:ancient_chestplate', 'undergarden:ancient_leggings', null], Cardboard: fullSet('create:cardboard')] +
		['copper', 'netherite'].collectEntries { [("${it.capitalize()} diving".toString()):
			["create:${it}_diving_helmet", "create:${it}_backtank", null, "create:${it}_diving_boots"]] },
]
if (quick) {
	def shareButton = hubChecks.find { it.id == 'share_code' }.setup
	labChecks = []
	hubChecks = []
	rooms = [[id: 'quick', title: 'Quick checks', side: 1, mode: 'survival', depth: 16, checks: [
		check('q_modded', ['Modded', 'armor'], ['Look at the', 'two back rows'], ['Trims show and', 'styles move'], ['function checks:modded']),
		check('q_modded_own', ['Trim your', 'own modded'], ['Blue, smith it,', 'wear it, F5'], ['Trim on you,', 'icon and hand'],
			[give(item('coast_armor_trim_smithing_template')), give(dust(['gold'], [style: 'magmatic', count: 4]))] +
				['deeperdarker:warden_helmet', 'undergarden:froststeel_chestplate', 'cataclysm:ignitium_leggings', 'immersive_armors:heavy_boots'].collect {
					"execute at @p run summon minecraft:item ~ ~ ~ {Item:{id:\"${it}\",count:1}}".toString() }),
		check('q_styles', ['Styles'], ['Look at the', 'front row'], ['All 7 move,', 'none missing']),
		check('q_items', ['Held, bag,', 'dropped'], ['Blue: hold it,', 'open bag, drop'], ['Trim shows in', 'all three'],
			[give(item('netherite_chestplate', 1, trim(style: 'voided'))), give(item('diamond_helmet', 1, trim(material: 'emerald', style: 'slime')))]),
		check('q_rejoin', ['Rejoin'], ['Save a dust,', 'quit, rejoin'], ['Journal and', 'items kept'], [give(item('trimsgalore:trimming_journal')), give(dust(['gold', 'diamond']))]),
		check('q_config', ['Config'], ['Esc, Mods, our', 'Config button'], ['Our config', 'screen opens']),
		check('q_mortar', ['Mortar'], ['Blue: grind', 'both items'], ['A dust and an', 'advancement'],
			['advancement revoke @p only trimsgalore:gem_slime', give(item(additiveOf('slime'))), give(item('trimsgalore:stylish_gem'))]),
		check('q_smith', ['Smithing'], ['Blue: smith,', 'then wear it'], ['Trim has the', 'mixed color'],
			[give(dust(['gold', 'diamond'])), give(item('iron_chestplate')), give(item('coast_armor_trim_smithing_template'))]),
		check('q_tuner', ['Dust Tuner'], ['Fill Needs,', 'then Craft'], ['You get the', 'dust']),
		check('q_stop', ['Pulse stops'], ['Pulsing, then', 'Advanced: hover'], ['Tip says how', 'to remove one']),
		check('q_station', ['Station'], ['Draw, write on', 'a blank'], ['New template', 'in offhand']),
		check('q_grind', ['Grindstone'], ['Blue: put each', 'in, read hint'], ['Neat lines,', 'you get shards'],
			[give(trimmed), give(item('iron_boots', 1, trim())), give(item('coast_armor_trim_smithing_template'))]),
	], fill: { r ->
		STYLES.eachWithIndex { style, i ->
			int u = 5 + 3 * i
			stand(r.out, r.x(u) + 0.5d, r.z(4) + 0.5d, r.yaw, armor('netherite', trim(material: STYLE_MATERIALS[style], style: style, glow: i % 2 == 1)), r.tag)
			label(r.out, r.x(u) + 0.5d, Y + 2.4d, r.z(4) + 0.5d, STYLE_NAMES[style], r.tag)
		}
		functions['modded'] = ['kill @e[tag=modded]']
		MODDED.eachWithIndex { sets, row ->
			int v = 8 + 3 * row
			sets.eachWithIndex { name, ids, i ->
				int u = 15 - sets.size() + 2 * i
				def worn = ids.collect { id -> id == null ? null
					: item(id.toString(), 1, trim(material: ['gold', 'diamond', 'redstone', 'emerald'][i % 4], style: STYLES[i % STYLES.size()])) }
				stand(functions['modded'], r.x(u) + 0.5d, r.z(v) + 0.5d, r.yaw, [head: worn[0], chest: worn[1], legs: worn[2], feet: worn[3]], 'modded')
				label(r.out, r.x(u) + 0.5d, Y + 2.4d, r.z(v) + 0.5d, name, r.tag)
			}
		}
		// The blocks along one side, their supplies along the other.
		['trimsgalore:mortar_and_pestle', 'trimsgalore:dust_tuner', 'trimsgalore:trimming_station', 'minecraft:smithing_table',
			'minecraft:grindstone[face=floor]'].eachWithIndex { block, i -> set(r.out, r.x(28), Y, r.z(2 + 2 * i), block) }
		[['Materials', materials()], ['Additives', additives()], ['Templates', templates()],
			['Dusts, armor', STYLES.collect { gemDust(it) } + [dust(['gold', 'diamond'])] + (armor('diamond', null).values() as List) +
				[item('trimsgalore:trimming_journal'), item('trimsgalore:blank_trim_template', 16)]]].eachWithIndex { c, i ->
			chest(r.out, r.x(0), r.z(3 + 2 * i), 'west', c[1])
			label(r.out, r.x(0) + 0.5d, Y + 1.3d, r.z(3 + 2 * i) + 0.5d, c[0], r.tag)
		}
	}]]
	// 1.20.1's own dozen: what differs most there is item data (NBT) and everything that reads it, not the loaders.
	if (ver.stackNbt) {
		if (loader == 'fabric') {
			MODDED = MODDED.collect { row -> row.findAll { name, ids -> !(ids[0].split(':')[0] in ['undergarden', 'cataclysm']) } }
		}
		def enchanted = ['minecraft:enchantments': ['minecraft:protection': 4]]
		def quickRoom = rooms[0]
		quickRoom.checks = [
			check('q_data', ['Item data'], ['Blue: drop,', 'anvil, copy'], ['Stacks again,', 'trim stays'],
				['gamemode creative @p', give(item('iron_chestplate', 1, trim())), give(dust(['gold', 'diamond']))]),
			check('q_trade', ['Trade'], ['Blue, then', 'trade: all 3'], ['It takes yours,', 'sells trimmed'],
				[give(dust(['gold'])), give(item('iron_chestplate', 1, trim()))]),
			check('q_smith', ['Smithing'], ['Blue: smith,', 'check back rows'], ['Mixed color,', 'mods trimmed'],
				[give(dust(['gold', 'diamond'])), give(item('iron_chestplate')), give(item('coast_armor_trim_smithing_template'))] +
					['deeperdarker:warden_helmet', 'undergarden:froststeel_chestplate', 'cataclysm:ignitium_leggings', 'immersive_armors:heavy_boots'].collect {
						"execute at @p run summon minecraft:item ~ ~ ~ {Item:{id:\"${it}\",Count:1b}}".toString() }),
			check('q_mortar', ['Mortar'], ['Blue: grind', 'both items'], ['A dust and an', 'advancement'],
				['advancement revoke @p only trimsgalore:gem_slime', give(item(additiveOf('slime'))), give(item('trimsgalore:stylish_gem'))]),
			check('q_tuner', ['Dust Tuner'], ['Fill Needs,', 'then Craft'], ['You get the', 'dust']),
			check('q_station', ['Station'], ['Draw, write on', 'a blank'], ['New template', 'in offhand']),
			check('q_journal', ['Journal,', 'share code'], ['Blue: copy,', 'Paste, rejoin'], ['The dust is', 'there and kept'],
				[give(item('trimsgalore:trimming_journal'))] + shareButton),
			check('q_grind', ['Grindstone'], ['Blue: put each', 'in, read hint'], ['Neat lines,', 'you get shards'],
				[give(trimmed), give(item('iron_boots', 1, trim())), give(item('coast_armor_trim_smithing_template'))]),
			check('q_drawn', ['Drawn trims'], ['Blue. Config:', 'drawn off, on'], ['Drawing goes,', 'then is back'],
				wear('netherite', drawnTrim()) + [give(item('netherite_chestplate', 1, drawnTrim()))]),
			check('q_glint', ['Glint'], ['Blue: F5,', 'open the bag'], ['Glint on top,', 'trim stays'],
				wear('netherite', enchanted + trim(style: 'voided')) + [give(item('diamond_chestplate', 1, enchanted + trim(material: 'redstone')))]),
			check('q_echo', ['Echoing'], ['Blue, then hit', 'note blocks'], ['Echo sounds,', 'blooms spread'],
				wear('netherite', trim(material: 'amethyst', style: 'echoing'))),
			check('q_shaders', ['Voided, glow,', 'shaders'], ['Pack on: Blue,', 'F5, walk'], ['Stars hold,', 'glow shines'],
				wear('netherite', trim(style: 'voided')) + [give(item('netherite_chestplate', 1, trim(style: 'magmatic', glow: true)))]),
		]
		def rows = quickRoom.fill
		quickRoom.fill = { r ->
			rows.call(r)
			set(r.out, r.x(28), Y, r.z(12), 'minecraft:anvil')
			set(r.out, r.x(28), Y, r.z(14), 'minecraft:note_block')
			// The trades compare item NBT: a dust and a trimmed piece in, a trimmed piece out.
			def plate = item('iron_chestplate', 1, trim())
			def offers = [[dust(['gold'], [count: 8]), item('emerald')], [item('emerald'), plate], [plate, item('emerald')]].collect { buy, sell ->
				"{buy:{${stack(buy)}},sell:{${stack(sell)}},maxUses:999,rewardExp:0b}".toString() }
			r.out << "summon minecraft:villager ${r.x(2) + 0.5d} ${Y} ${r.z(13) + 0.5d} {Tags:[\"checks\",\"${r.tag}\"],Rotation:[${r.yaw}f,0f],NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b,VillagerData:{profession:\"minecraft:armorer\",level:5,type:\"minecraft:plains\"},Offers:{Recipes:[${offers.join(',')}]}}".toString()
			label(r.out, r.x(2) + 0.5d, Y + 2.4d, r.z(13) + 0.5d, 'Trade', r.tag)
		}
	}
}

// ---- the lineup: a hall to walk through and only look at. The user names the numbers that look wrong. ----
if (lineup) {
	// As the smithing table writes a dust trim, so icons take the path players see.
	def dusted = { List materials, String pattern = 'coast' ->
		['trimsgalore:trim': [pattern: "minecraft:${pattern}".toString(), palette: [type: 'blend',
			composition: materials.toSorted().collect { [material: "minecraft:${it}".toString(), weight: 840.intdiv(materials.size())] }], glow: false]]
	}
	def styled = { String style, boolean glow = false -> trim(material: STYLE_MATERIALS[style], style: style, glow: glow) }
	def enchanted = ['minecraft:enchantments': ['minecraft:protection': 4]]
	def looks = [pulsing: 'Slowly gets brighter and darker', twinkling: 'Small sparkles come and go', magmatic: 'Lava flows through the trim',
		gateway: 'Portal swirls move in the trim', voided: 'Stars drift in a dark sky', echoing: 'Trim breathes, specks glow',
		slime: 'Colors slide downward']
	rooms = [[id: 'lineup', title: 'Lineup', side: 1, mode: 'creative', width: 86, depth: 13, checks: [], fill: { r ->
		int number = 0
		def words = { int u, int v, String name, String see ->
			label(r.out, r.x(u) + 0.5d, Y + (see ? 2.75d : 2.3d), r.z(v) + 0.5d, "${++number}. ${name}".toString(), r.tag)
			if (see) label(r.out, r.x(u) + 0.5d, Y + 2.3d, r.z(v) + 0.5d, see, r.tag)
		}
		def show = { int u, int v, float yaw, String name, String see, Map worn, boolean arms = false ->
			stand(r.out, r.x(u) + 0.5d, r.z(v) + 0.5d, yaw, worn, r.tag, arms)
			words(u, v, name, see)
		}
		// Far wall: the styles, then armor kinds.
		(STYLES.collect { [STYLE_NAMES[it], looks[it], armor('netherite', styled(it))] } + [
			['Drawn trim', 'A cross and stripes, in gold', armor('netherite', drawnTrim())],
			['Gold and diamond dust', 'One blended color', armor('iron', dusted(['gold', 'diamond']))],
			['Dyed leather', 'Blue leather, gold trim', armor('leather', ['minecraft:dyed_color': 3368652] + dusted(['gold']))],
			['Iron on iron', 'Trim is darker than the armor', armor('iron', dusted(['iron']))],
			['Gold on gold', 'Trim is darker than the armor', armor('golden', dusted(['gold']))],
			['Enchanted', 'Shimmer on top, red trim stays', armor('diamond', enchanted + dusted(['redstone']))],
			['Enchanted Voided', 'Shimmer on top, stars stay', armor('netherite', enchanted + styled('voided'))],
		]).eachWithIndex { s, i -> show(3 + 4 * i, 11, r.yaw, s[0], s[1], s[2]) }
		r.out << "summon minecraft:husk ${r.x(59) + 0.5d} ${Y} ${r.z(11) + 0.5d} {Tags:[\"checks\",\"${r.tag}\"],Rotation:[${r.yaw}f,0f],NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b,${equipment(armor('golden', dusted(['diamond'])))}}".toString()
		words(59, 11, 'Zombie', 'Trim sits right on its body')
		// Door wall: every pattern, then icons in frames (chestplates over dusts), held and dropped.
		PATTERNS.eachWithIndex { p, i -> show(5 + 2 * i, 1, 0f, p.capitalize(), null, armor('iron', dusted([['gold'], ['redstone'], ['emerald'], ['amethyst']][i % 4], p))) }
		def framed = { int u, int up, Map content ->
			int x = r.x(u), y = Y + up, z = r.z(0)
			r.out << "summon minecraft:item_frame ${x} ${y} ${z} {Tags:[\"checks\",\"${r.tag}\"],Facing:3b,Fixed:1b,TileX:${x},TileY:${y},TileZ:${z},block_pos:[I;${x},${y},${z}],Pos:[${x + 0.5d}d,${y + 0.5d}d,${z + 0.5d}d],Item:{${stack(content)}}}".toString()
		}
		(STYLES.collect { [item('netherite_chestplate', 1, styled(it)), gemDust(it, 1)] } +
			[[item('netherite_chestplate', 1, drawnTrim()), dust(['gold', 'diamond'], [count: 1])],
				[item('iron_chestplate', 1, dusted(['gold', 'diamond'])), dust(['redstone'], [count: 1])]]).eachWithIndex { pair, i ->
			framed(43 + i, 2, pair[0])
			framed(43 + i, 1, pair[1])
		}
		label(r.out, r.x(47) + 0.5d, Y + 3.45d, r.z(0) + 0.5d, "${++number}. Item icons: each chestplate shows its trim".toString(), r.tag)
		label(r.out, r.x(47) + 0.5d, Y + 0.3d, r.z(0) + 0.7d, "${++number}. Dusts: same look as the chestplate above".toString(), r.tag)
		show(55, 1, 0f, 'Held', 'Trim shows on the item in hand', [mainhand: item('diamond_chestplate', 1, dusted(['redstone']))], true)
		r.out << "summon minecraft:item ${r.x(59) + 0.5d} ${Y} ${r.z(1) + 0.5d} {Tags:[\"checks\",\"${r.tag}\"],Age:-32768s,PickupDelay:32767s,Item:{${stack(item('diamond_chestplate', 1, dusted(['redstone'])))}}}".toString()
		words(59, 1, 'Dropped', 'Trim shows on the item')
		// Dark room, behind two walls with doors at opposite ends so the hall's light stays out.
		[64, 68].each { u -> fill(r.out, r.x(u), Y, r.z(0), r.x(u), Y + 3, r.z(12), 'minecraft:black_concrete') }
		fill(r.out, r.x(64), Y, r.z(5), r.x(64), Y + 2, r.z(6), 'minecraft:air')
		fill(r.out, r.x(68), Y, r.z(0), r.x(68), Y + 2, r.z(1), 'minecraft:air')
		fill(r.out, r.x(65), Y + 4, r.z(0), r.x(85), Y + 4, r.z(12), 'minecraft:black_concrete')
		label(r.out, r.x(63) + 0.5d, Y + 2.7d, r.z(5) + 1d, 'Dark room: glowing trims', r.tag)
		[['No glow', 'Stays dark, for comparison', dusted(['gold'])], ['Glowing gold', 'Bright in the dark', trim(glow: true, style: 'pulsing')],
			['Glowing Magmatic', 'Bright lava', styled('magmatic', true)], ['Glowing Voided', 'Bright stars', styled('voided', true)],
			['Glowing Echoing', 'Bright specks', styled('echoing', true)]].eachWithIndex { s, i -> show(70 + 3 * i, 10, r.yaw, s[0], s[1], armor('netherite', s[2])) }
		// Optional: on yourself.
		[voided: 'Voided', echoing: 'Echoing'].eachWithIndex { style, name, i ->
			functions["wear_${style}".toString()] = wear('netherite', styled(style, true))
			button(r.out, r.x(61 + 2 * i), Y + 1, r.z(0) - 1, -1, 'minecraft:light_blue_concrete', "checks:wear_${style}")
			sign(r.out, r.x(61 + 2 * i), Y + 2, r.z(0), 'south', ['If you like:', "wear ${name}".toString(), 'then press F5'])
		}
		// Other mods' sets down the middle; without those mods the stands are bare and go away again.
		int first = number
		def sets = MODDED.collectMany { row -> row.collect { name, ids -> [name, ids] } }
		// Immersive Armors draws trims itself on 1.20.1 and knows only vanilla's (known limit): nothing to look at.
		if (ver.stackNbt) sets.removeAll { it[1][0].startsWith('immersive_armors:') }
		functions['modded'] = ['kill @e[tag=modded]']
		sets.eachWithIndex { s, i ->
			def worn = s[1].collect { id -> id == null ? null : item(id.toString(), 1, trim(material: ['gold', 'diamond', 'redstone', 'emerald'][i % 4], style: STYLES[i % STYLES.size()])) }
			stand(functions['modded'], r.x(4 + 3 * i) + 0.5d, r.z(6) + 0.5d, r.yaw, [head: worn[0], chest: worn[1], legs: worn[2], feet: worn[3]], 'modded')
			functions['modded'] << "execute positioned ${r.x(4 + 3 * i) + 0.5d} ${Y} ${r.z(6) + 0.5d} run data merge entity @e[tag=modded,limit=1,sort=nearest] {CustomNameVisible:1b,CustomName:${text([text: "${first + i + 1}. ${s[0]}".toString()])}}".toString()
		}
		functions['modded'] << "execute as @e[tag=modded] unless data entity @s ${ver.armorLists ? 'ArmorItems[3].id' : 'equipment.head'} run kill @s".toString()
	}]]
}

// ---- layout ----
def ordered = rooms + [workshop]
int n = 0
(rooms.collectMany { it.checks } + labChecks + hubChecks).each { it.n = ++n; checks << it }
// Where the workshop goes in the corridor: after the echo range.
ordered = quick ? rooms : rooms.takeWhile { it.id != 'crowd' } + [workshop] + rooms.dropWhile { it.id != 'crowd' }

def cursor = [(-1): 3, (1): 3]
ordered.each { r ->
	int far = r.checks.size() > 6 ? (r.checks.size() + 1).intdiv(2) : r.checks.size()
	r.farCount = far
	r.width = r.id == 'workshop' ? 17 : Math.max(r.width ?: 0, Math.max(17, 4 * far + 5))
	r.depth = r.depth ?: 11
	r.x0 = cursor[r.side] + 1
	cursor[r.side] = r.x0 + r.width + 2
}
int end = Math.max(cursor[-1], cursor[1])
int labX = end + 17, labZ = -8

/** Positions inside a room: u from the left as seen walking in, v from the door wall. */
def place = { Map r ->
	int dir = r.side
	r.x = { int u -> dir == 1 ? r.x0 + r.width - 1 - u : r.x0 + u }
	r.z = { int v -> dir * (6 + v) }
	r.yaw = (dir == 1 ? 180f : 0f)
	r.back = dir == 1 ? 'north' : 'south' // what faces the door
	r.tag = "room_${r.id}".toString()
}

def lights = { List out, int x1, int x2, int z1, int z2, int y ->
	for (int x = x1 + 1; x <= x2; x += 3) {
		for (int z = Math.min(z1, z2) + 1; z <= Math.max(z1, z2); z += 3) {
			set(out, x, y, z, 'minecraft:sea_lantern')
		}
	}
}

def shell = { List out, int x1, int x2, int z1, int z2, int top ->
	fill(out, x1 - 1, Y - 1, z1, x2 + 1, top, z2, 'minecraft:air')
	fill(out, x1 - 1, Y - 1, z1, x2 + 1, Y - 1, z2, 'minecraft:polished_andesite')
	fill(out, x1 - 1, top, z1, x2 + 1, top, z2, 'minecraft:smooth_quartz')
	[x1 - 1, x2 + 1].each { fill(out, it, Y, z1, it, top - 1, z2, 'minecraft:smooth_quartz') }
}

// Room labels, seen from the corridor.
def doorLabel = { List out, Map r, String words ->
	double x = r.id == 'workshop' ? r.x(8) + 0.5d : Math.max(r.x(1), r.x(2))
	label(out, x, Y + 2.3d, r.side < 0 ? -1.6d : 2.6d, words, 'corridor')
}

ordered.each { r ->
	place(r)
	List out = []
	int dir = r.side, x1 = r.x0, x2 = r.x0 + r.width - 1
	def box = "x=${x1},y=${Y},z=${Math.min(r.z(0), r.z(r.depth - 1))},dx=${r.width - 1},dy=3,dz=${r.depth - 1}".toString()
	r.box = box
	if (r.id == 'workshop') {
		// The playtest workshop as it is; its doorway faces the corridor. Its build clears a margin: floor it again.
		int cx = r.x0 + 8, z = 5
		out << "execute positioned ${cx} ${Y} ${z} run function playtest:workshop".toString()
		fill(out, cx - 8, Y - 1, z - 1, cx + 8, Y - 1, z + 11, 'minecraft:grass_block replace minecraft:air')
		fill(out, cx - 1, Y - 1, 3, cx + 1, Y - 1, z, 'minecraft:polished_andesite')
		fill(out, cx, Y, 3, cx, Y + 1, z, 'minecraft:air')
		fill(out, cx - 1, Y, 3, cx - 1, Y + 2, 4, 'minecraft:stone_bricks')
		fill(out, cx + 1, Y, 3, cx + 1, Y + 2, 4, 'minecraft:stone_bricks')
		fill(out, cx - 1, Y + 2, 3, cx + 1, Y + 2, 4, 'minecraft:stone_bricks')
		[-2, 2].each { x -> [2, 5, 8].each { dz -> set(out, cx + x, Y + 4, z + dz, 'minecraft:sea_lantern') } }
		r.box = "x=${cx - 6},y=${Y},z=6,dx=12,dy=3,dz=8".toString()
		functions['room/workshop'] = out
		return
	}
	int zNear = dir * 5, zFar = r.z(r.depth)
	out << "kill @e[tag=${r.tag}]".toString()
	out << "execute positioned ${x1} ${Y - 1} ${Math.min(dir * 4, zFar + dir)} run kill @e[type=minecraft:item,dx=${r.width - 1},dy=5,dz=${Math.abs(zFar + dir - dir * 4)}]".toString()
	shell(out, x1, x2, Math.min(dir * 4, zFar + dir), Math.max(dir * 4, zFar + dir), Y + 4)
	fill(out, x1 - 1, Y, dir * 4, x2 + 1, Y + 3, zNear, 'minecraft:smooth_quartz')
	fill(out, x1 - 1, Y, zFar, x2 + 1, Y + 3, zFar + dir, 'minecraft:smooth_quartz')
	lights(out, x1, x2, r.z(0), r.z(r.depth - 1), Y + 4)
	// The door, two wide, through the corridor wall.
	fill(out, Math.min(r.x(1), r.x(2)), Y, dir * 3, Math.max(r.x(1), r.x(2)), Y + 2, zNear, 'minecraft:air')
	fill(out, Math.min(r.x(1), r.x(2)), Y - 1, dir * 3, Math.max(r.x(1), r.x(2)), Y - 1, zNear, 'minecraft:polished_andesite')
	button(out, r.x(3), Y + 1, zNear, -dir, 'minecraft:yellow_concrete', "checks:room/${r.id}")
	sign(out, r.x(3), Y + 2, zNear + dir, facing(-dir), ['Reset room'])
	set(out, r.x(3), Y + 2, zNear, 'minecraft:yellow_concrete')
	r.checks.eachWithIndex { c, i ->
		boolean far = i < r.farCount
		c.x = far ? r.x(2 + 4 * i) : r.x(r.width - 3 - 4 * (i - r.farCount))
		c.z = far ? zFar : zNear
		c.look = far ? dir : -dir
		c.hub = false
		station(out, c)
	}
	r.out = out
	if (r.id == 'styles') {
		def b = "${x1} ${Y + 4} ${Math.min(r.z(0), r.z(r.depth - 1))} ${x2} ${Y + 4} ${Math.max(r.z(0), r.z(r.depth - 1))}"
		def c = lightsOut
		button(out, c.x, Y, c.z, c.look, 'minecraft:light_blue_concrete', "checks:setup/${c.id}")
		functions["setup/${c.id}".toString()] = ["fill ${b} minecraft:black_concrete replace minecraft:sea_lantern".toString()]
	}
	r.fill.call(r)
	r.checks.each { out << "function checks:paint/${it.id}".toString() }
	functions["room/${r.id}".toString()] = out
}

int hx1 = -30, hx2 = -2
if (!quick) {
	// ---- hub ----
	List hub = []
	shell(hub, hx1, hx2, -11, 11, Y + 7)
	fill(hub, hx1 - 1, Y, -11, hx2 + 1, Y + 6, -10, 'minecraft:smooth_quartz')
	fill(hub, hx1 - 1, Y, 10, hx2 + 1, Y + 6, 11, 'minecraft:smooth_quartz')
	fill(hub, hx2 + 1, Y, -9, hx2 + 1, Y + 6, 9, 'minecraft:smooth_quartz')
	fill(hub, hx2 + 1, Y, -2, hx2 + 1, Y + 3, 2, 'minecraft:air')
	lights(hub, hx1, hx2, -9, 9, Y + 7)
	hubChecks.eachWithIndex { c, i ->
		boolean north = i < 7
		c.x = north ? -28 + 4 * i : -4 - 4 * (i - 7)
		c.z = north ? -10 : 10
		c.look = north ? -1 : 1
		c.hub = true
		station(hub, c)
	}
	// The results board on the west wall: one block and sign per check, left to right, top to bottom.
	assert checks.size() <= 108
	checks.eachWithIndex { c, i ->
		int col = i % 18, row = i.intdiv(18)
		c.board = "${hx1 - 1} ${Y + 5 - row} ${8 - col}".toString()
		set(hub, hx1 - 1, Y + 5 - row, 8 - col, 'minecraft:white_concrete')
		sign(hub, hx1, Y + 5 - row, 8 - col, 'east', ["${c.n}".toString()] + c.name)
	}
	label(hub, hx1 + 0.8d, Y + 6.4d, 0.5d, 'Results: green = pass, red = fail', 'corridor')
	label(hub, -12.5d, Y + 3.2d, -8.5d, 'Checks outside this world', 'corridor')
	label(hub, -12.5d, Y + 3.2d, 9.5d, 'Checks outside this world', 'corridor')
	// The failed list, on a pedestal.
	set(hub, -10, Y - 1, -4, 'minecraft:command_block{Command:"function checks:failed"}')
	set(hub, -10, Y, -4, 'minecraft:quartz_block')
	set(hub, -10, Y + 1, -4, 'minecraft:stone_button[face=floor]')
	label(hub, -9.5d, Y + 2.4d, -3.5d, 'List failed (or /function checks:failed)', 'corridor')
	label(hub, -3.5d, Y + 2.8d, 0.5d, 'Rooms this way', 'corridor')
	label(hub, -9.5d, Y + 2.4d, 4.5d, 'Blue = set up, Yellow = reset room', 'corridor')
	// Keep the hub loaded, so Pass and Fail pressed far away still paint the board.
	hub << "forceload add ${hx1 - 1} -11 ${hx2} 11".toString()
	checks.each { if (it.hub) hub << "function checks:paint/${it.id}".toString() }

	// ---- corridor ----
	List corridor = []
	shell(corridor, 0, end - 1, -3, 3, Y + 4)
	fill(corridor, -1, Y - 1, -2, end, Y - 1, 2, 'minecraft:smooth_stone')
	fill(corridor, 0, Y, -3, end - 1, Y + 3, -3, 'minecraft:smooth_quartz')
	fill(corridor, 0, Y, 3, end - 1, Y + 3, 3, 'minecraft:smooth_quartz')
	fill(corridor, end, Y, -2, end, Y + 3, 2, 'minecraft:air')
	fill(corridor, -1, Y, -2, 0, Y + 3, 2, 'minecraft:air')
	lights(corridor, 0, end - 1, -2, 2, Y + 4)
	ordered.each { r ->
		def numbers = r.checks ? " (${r.checks.first().n}-${r.checks.last().n})" : ''
		doorLabel(corridor, r, "${r.title}${numbers}".toString())
	}
	label(corridor, end - 1.5d, Y + 2.8d, 0.5d, "Shader lab (${labChecks.first().n}-${labChecks.last().n})".toString(), 'corridor')

	// ---- shader lab ----
	List lab = ["execute positioned ${labX} ${Y} ${labZ} run function playtest:shaderlab".toString()]
	// The lab's build clears a margin around its floor: floor it again.
	fill(lab, labX - 16, Y - 1, labZ - 1, labX + 16, Y - 1, labZ + 24, 'minecraft:smooth_basalt replace minecraft:air')
	fill(lab, labX - 16, Y - 1, labZ + 21, labX + 16, Y - 1, labZ + 24, 'minecraft:smooth_basalt')
	fill(lab, labX - 14, Y, labZ + 23, labX + 14, Y + 3, labZ + 24, 'minecraft:black_concrete')
	labChecks.eachWithIndex { c, i ->
		c.x = labX + 11 - 4 * i
		c.z = labZ + 23
		c.look = 1
		c.hub = false
		station(lab, c)
	}
	button(lab, labX + 13, Y + 1, labZ + 23, 1, 'minecraft:yellow_concrete', 'checks:room/shaderlab')
	sign(lab, labX + 13, Y + 2, labZ + 22, 'north', ['Reset room'])
	labChecks.each { lab << "function checks:paint/${it.id}".toString() }
	functions['room/shaderlab'] = lab
	functions['hub'] = hub
	functions['corridor'] = corridor
}

// ---- pass, fail, the board, the failed list ----
checks.each { c ->
	def words = "${c.n} ${c.name.join(' ')}".toString()
	def score = "#${c.id} checks".toString()
	[['pass', 1, 'PASS', 'green'], ['fail', 2, 'FAIL', 'red']].each { verdict, value, word, color ->
		functions["${verdict}/${c.id}".toString()] = ["scoreboard players set ${score} ${value}".toString(), "function checks:paint/${c.id}".toString(),
			"tellraw @a ${JsonOutput.toJson([text: "${word}: ${words}".toString(), color: color])}".toString()]
	}
	def station = "${c.x} ${Y + 2} ${c.z}".toString()
	functions["paint/${c.id}".toString()] = [c.board, station].findAll().collectMany { at -> [
		"execute if score ${score} matches 1 run setblock ${at} minecraft:lime_concrete".toString(),
		"execute if score ${score} matches 2 run setblock ${at} minecraft:red_concrete".toString(),
		"execute unless score ${score} matches 1..2 run setblock ${at} minecraft:white_concrete".toString()] }
	functions["failed/${c.id}".toString()] = [
		'scoreboard players add #failed checks 1',
		"tellraw @a ${JsonOutput.toJson([text: words, color: 'red', (ver.click): [action: 'copy_to_clipboard', value: words]])}".toString(),
		"data modify storage checks:out next set value \"; ${words}\"".toString(),
		'function checks:append with storage checks:out']
}
functions['failed'] = ['scoreboard players set #failed checks 0', 'data modify storage checks:out list set value ""'] +
	checks.collect { "execute if score #${it.id} checks matches 2 run function checks:failed/${it.id}".toString() } +
	["execute if score #failed checks matches 0 run tellraw @a ${JsonOutput.toJson([text: 'No check is marked as failed.'])}".toString(),
		'execute if score #failed checks matches 1.. run function checks:copy_all with storage checks:out']
// Macros ($ lines) build the one-click list.
functions['append'] = ['$data modify storage checks:out list set value "$(list)$(next)"']
functions['copy_all'] = ['$tellraw @a ' + JsonOutput.toJson([text: '[Click to copy the failed list]', color: 'yellow', underlined: true,
	(ver.click): [action: 'copy_to_clipboard', value: "Failed on ${mc}".toString() + '$(list)']])]

// 1.20.1 has no macros: no one-click list there; each failed line is still a click to copy.
if (ver.macros == false) {
	functions.remove('append')
	functions.remove('copy_all')
	functions.findAll { it.key.startsWith('failed') }.values().each { lines -> lines.removeAll { it.contains('checks:out') } }
}

// ---- entering rooms ----
List tick = ['execute as @a[tag=!checks_joined] run function checks:join']
def areas = ordered.collect { [id: it.id, box: it.box, mode: it.mode] } +
	(quick ? [] : [[id: 'hub', box: "x=${hx1},y=${Y},z=-9,dx=${hx2 - hx1},dy=5,dz=18".toString(), mode: 'creative'],
		[id: 'shaderlab', box: "x=${labX - 15},y=${Y},z=${labZ},dx=30,dy=8,dz=22".toString(), mode: 'creative']])
areas.each { a ->
	def tag = "in_${a.id}".toString()
	tick << "execute as @a[tag=!${tag},${a.box}] run function checks:enter/${a.id}".toString()
	tick << "execute as @a[tag=${tag}] unless entity @s[${a.box}] run tag @s remove ${tag}".toString()
	def enter = ["tag @s add ${tag}".toString(), "gamemode ${a.mode} @s".toString()]
	// Rooms are ready to use: every pattern known, except in the progression room.
	if (a.id != 'progression' && a.id != 'hub') enter << 'trimsgalore knowledge set 18'
	// Only the shader lab changes time and weather.
	if (a.id == 'hub') enter += ['time set noon', 'weather clear']
	functions["enter/${a.id}".toString()] = enter
}
functions['tick'] = tick
def start = quick ? "${rooms[0].x(14)} ${Y} ${rooms[0].z(2)}".toString() : "-17 ${Y} 0".toString()
functions['join'] = ['tag @s add checks_joined', quick ? "tp @s ${start} 0 0".toString() : "tp @s -16.5 ${Y} 0.5 -90 0".toString(), 'gamemode creative @s'] +
	(quick ? ['function checks:modded'] : [])
functions['load'] = ['scoreboard objectives add checks dummy']

// ---- the one-time build ----
functions['build'] = ["forceload add ${hx1 - 2} -32 ${labX + 17} 32".toString(), 'scoreboard objectives add checks dummy'] +
	ver.rules.collect { rule, value -> "gamerule ${rule} ${value}".toString() } +
	['difficulty easy', 'time set noon', 'weather clear'] + (quick ? [] : ['function checks:corridor', 'function checks:hub']) +
	ordered.collect { "function checks:room/${it.id}".toString() } +
	(quick ? [] : ['function checks:room/shaderlab']) + ["setworldspawn ${start} ${ver.spawnAngle}".toString(), "forceload remove ${hx1 - 2} -32 ${labX + 17} 32".toString()] +
	(quick ? [] : ["forceload add ${hx1 - 1} -11 ${hx2} 11".toString()]) + ['say Checks world built.']

// ---- write ----
def pack = new File(out, 'trims_galore_checks')
pack.deleteDir()
def write = { String path, String content ->
	def file = new File(pack, path)
	file.parentFile.mkdirs()
	file.setText(content, 'UTF-8')
}
write('pack.mcmeta', JsonOutput.prettyPrint(JsonOutput.toJson([pack: [description: 'Trims Galore: the by-hand check world'] + ver.mcmeta])))
def folder = ver.functionDir ?: 'function'
functions.each { name, lines -> write("data/checks/${folder}/${name}.mcfunction", lines.join('\n') + '\n') }
['load', 'tick'].each { write("data/minecraft/tags/${folder}/${it}.json", JsonOutput.toJson([values: ["checks:${it}".toString()]])) }
println "trims_galore_checks ${mc}: ${checks.size()} checks, ${functions.size()} functions"
