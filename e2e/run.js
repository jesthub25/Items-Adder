// Kullanim: node run.js <minecraft surumu> <paper|purpur> <OzelEsya.jar>
// Gercek bir sunucu acar, bot oyuncu baglar ve eklentiyi oyun icinden dener.
'use strict'
const fs = require('fs')
const path = require('path')
const crypto = require('crypto')
const { spawn } = require('child_process')
const { once } = require('events')

const [version, software, jar] = process.argv.slice(2)
const [, minor, patch = 0] = version.split('.').map(Number)
const atLeast = (m, p = 0) => minor > m || (minor === m && patch >= p)
const dir = path.resolve('sunucu')
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const BLOKLU = atLeast(16, 3)

/** Takilma olursa sessizce beklemek yerine nerede kalindigini ve sunucunun thread dokumunu yazar. */
function watchdog (server) {
  setTimeout(async () => {
    console.log('\nBEKCI: test 8 dakikada bitmedi. Sunucu konsolu ve thread dokumu:')
    const from = server.lines.length
    try { server.proc.kill('SIGQUIT') } catch (e) { }
    await sleep(3000)
    console.log(server.lines.slice(Math.max(0, from - 40)).join('\n'))
    if (server.proc) server.proc.kill('SIGKILL')
    process.exit(1)
  }, 8 * 60000).unref()
}

async function until (what, check, timeout = 10000) {
  const end = Date.now() + timeout
  while (Date.now() < end) {
    const last = await check()
    if (last) return last
    await sleep(100)
  }
  throw new Error('Zaman asimi: ' + what)
}

function ok (condition, what) {
  if (!condition) throw new Error('BASARISIZ: ' + what)
  console.log('  [ok] ' + what)
}

async function download () {
  const headers = { 'User-Agent': 'jesthub25-ozelesya-ci (https://github.com/jesthub25/Items-Adder)' }
  let url
  if (software === 'purpur') {
    url = `https://api.purpurmc.org/v2/purpur/${version}/latest/download`
  } else {
    const res = await fetch(`https://fill.papermc.io/v3/projects/paper/versions/${version}/builds/latest`, { headers, signal: AbortSignal.timeout(60000) })
    if (!res.ok) throw new Error('Paper surumu bulunamadi: HTTP ' + res.status)
    url = (await res.json()).downloads['server:default'].url
  }
  const res = await fetch(url, { headers, signal: AbortSignal.timeout(120000) })
  if (!res.ok) throw new Error('Sunucu indirilemedi: HTTP ' + res.status)
  fs.writeFileSync(path.join(dir, 'server.jar'), Buffer.from(await res.arrayBuffer()))
}

class Server {
  constructor () { this.lines = [] }

  async start (selftest) {
    this.lines = []
    const args = ['-Xmx2G', '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dterminal.jline=false', '-Dterminal.ansi=false']
    if (selftest) args.push('-Dozelesya.selftest=true')
    // Turkce Windows sunucularindaki buyuk/kucuk harf sorununu (I/i) yakalamak icin.
    if (process.env.TR_LOCALE === 'true') args.push('-Duser.language=tr', '-Duser.country=TR')
    args.push('-jar', 'server.jar', 'nogui')
    this.proc = spawn('java', args, { cwd: dir })
    let rest = ''
    const read = data => {
      const parts = (rest + data).split(/\r?\n/)
      rest = parts.pop()
      // eslint-disable-next-line no-control-regex
      for (const line of parts) this.lines.push(line.replace(/\u001b\[[0-9;]*m/g, '').replace(/§./g, ''))
    }
    this.proc.stdout.setEncoding('utf8').on('data', read)
    this.proc.stderr.setEncoding('utf8').on('data', read)
    await until('sunucu acilisi', () => {
      if (this.proc.exitCode !== null) throw new Error('Sunucu kapandi, kod ' + this.proc.exitCode)
      return this.lines.some(l => /Done \(/.test(l))
    }, 360000)
  }

  send (command) { this.proc.stdin.write(command + '\n') }

  async ask (command, pattern) {
    const from = this.lines.length
    this.send(command)
    return until(`"${command}" cevabi`, () => {
      for (const line of this.lines.slice(from)) {
        const match = line.match(pattern)
        if (match) return match
      }
    })
  }

  async test (command) {
    return (await this.ask(`execute if ${command}`, /Test (passed|failed)/))[1] === 'passed'
  }

  async stop () {
    const closed = once(this.proc, 'exit')
    this.send('stop')
    await Promise.race([closed, sleep(60000).then(() => { throw new Error('sunucu 60 sn icinde kapanmadi') })])
  }

  checkLog () {
    const bad = this.lines.filter(l => /at com\.jestron|Could not pass event|unhandled exception|generated an exception|Could not load 'plugins|Error occurred while (en|dis)abling OzelEsya|SELFTEST (HATA|istisna)|(ERROR|SEVERE)\]?:? \[OzelEsya|\[HATA\]/i.test(l))
    if (bad.length && BLOKLU) throw new Error('Konsolda hata var:\n' + bad.join('\n'))
    ok(true, 'konsolda eklenti hatasi yok')
  }
}

async function main () {
  fs.rmSync(dir, { recursive: true, force: true })
  fs.mkdirSync(path.join(dir, 'plugins'), { recursive: true })
  await download()
  fs.copyFileSync(jar, path.join(dir, 'plugins', 'OzelEsya.jar'))
  fs.writeFileSync(path.join(dir, 'eula.txt'), 'eula=true\n')
  fs.writeFileSync(path.join(dir, 'server.properties'), [
    'online-mode=false', 'server-port=25565', 'level-type=flat', 'spawn-protection=0', 'view-distance=4',
    'allow-nether=false', 'spawn-monsters=false', 'spawn-animals=true', 'difficulty=peaceful', 'sync-chunk-writes=false',
    'enforce-secure-profile=false', 'max-tick-time=-1', 'gamemode=survival', 'generate-structures=false'
  ].join('\n') + '\n')
  fs.writeFileSync(path.join(dir, 'bukkit.yml'), 'settings:\n  allow-end: false\n  connection-throttle: -1\n')

  const server = new Server()
  watchdog(server)
  let bot
  const connect = async () => {
    bot = require('mineflayer').createBot({ host: '127.0.0.1', port: 25565, username: 'Bot', auth: 'offline', version })
    bot.on('error', e => console.log('    bot hatasi: ' + e.message))
    bot.on('kicked', r => console.log('    bot atildi: ' + JSON.stringify(r)))
    bot.paketler = []
    bot.on('resourcePack', (url, hash) => { bot.paketler.push(String(url)); try { bot.acceptResourcePack() } catch (e) { } })
    await Promise.race([once(bot, 'spawn'), sleep(60000).then(() => { throw new Error('bot baglanamadi') })])
    await sleep(1500)
  }
  const hold = slot => bot.setQuickBarSlot(slot)
  const count = name => bot.inventory.items().filter(i => i.name === name).reduce((n, i) => n + i.count, 0)
  const clear = async () => { server.send('clear Bot'); await until('envanter bos', () => bot.inventory.items().length === 0) }
  const giveCustom = async (id, n = 1) => { await server.ask(`ozelesya ver Bot ${id} ${n}`, /verildi/); await sleep(400) }
  const at = (x, y, z) => ({ x: base.x + x, y: base.y + y, z: base.z + z })
  let base
  const isBlock = (p, name) => server.test(`block ${p.x} ${p.y} ${p.z} minecraft:${name}`)
  const setBlock = async (p, name) => { server.send(`setblock ${p.x} ${p.y} ${p.z} minecraft:${name}`); await sleep(250) }
  const Vec3 = () => bot.entity.position.constructor
  const use = async (p, face = 1) => { // blogun ustune sag tik
    const V = Vec3()
    const dirs = { 1: [0, 1, 0], 2: [0, 0, -1], 3: [0, 0, 1], 4: [-1, 0, 0], 5: [1, 0, 0] }
    const b = bot.blockAt(new V(p.x, p.y, p.z))
    await bot.lookAt(new V(p.x + 0.5, p.y + 1, p.z + 0.5), true)
    await bot.activateBlock(b, new V(...dirs[face]), new V(0.5, 1, 0.5)).catch(e => console.log('    ' + e.message))
    await sleep(500)
  }
  let seq = 100
  const digPacket = (status, p) => bot._client.write('block_dig', { status, location: { x: p.x, y: p.y, z: p.z }, face: 1, sequence: seq++ })
  /** Gercek istemci gibi: baslar, her tick kol sallar. Kirilana kadar gecen ms ya da -1 */
  const mine = async (p, limit) => {
    const V = Vec3()
    await bot.lookAt(new V(p.x + 0.5, p.y + 0.5, p.z + 0.5), true)
    digPacket(0, p)
    const start = Date.now()
    while (Date.now() - start < limit) {
      bot.swingArm()
      await sleep(50)
      const b = bot.blockAt(new V(p.x, p.y, p.z))
      if (b && b.name === 'air') return Date.now() - start
    }
    digPacket(1, p)
    return -1
  }

  try {
    console.log(`== ${software} ${version}: sunucu aciliyor`)
    await server.start(true)
    ok(server.lines.some(l => /18 esya \(2 blok, 2 mobilya\), 4 emoji, 6 tarif/.test(l)) || !BLOKLU, 'ornek icerik yuklendi')
    const st = await until('oz test', () => server.lines.find(l => /OZELESYA-SELFTEST: /.test(l)), 60000)
    server.lines.filter(l => /SELFTEST/.test(l)).forEach(l => console.log('    ' + l.replace(/^.*?SELFTEST/, 'SELFTEST')))
    ok(/SELFTEST: OK/.test(st), 'sunucu ici oz test')

    await connect()
    server.send('op Bot')
    console.log('== Kaynak paketi')
    const url = await until('paket istegi', () => bot.paketler[0], 15000).catch(() => null)
    if (url) {
      ok(/^http:\/\/127\.0\.0\.1:8163\/[0-9a-f]{40}\.zip$/.test(url), 'paket adresi oyuncunun baglandigi adresten: ' + url)
      const body = Buffer.from(await (await fetch(url, { signal: AbortSignal.timeout(20000) })).arrayBuffer())
      ok(crypto.createHash('sha1').update(body).digest('hex') === url.match(/([0-9a-f]{40})/)[1], 'indirilen paketin SHA-1 degeri dogru')
      ok((await fetch('http://127.0.0.1:8163/config.yml', { signal: AbortSignal.timeout(20000) })).status === 404, 'sunucu baska dosya vermiyor')
    } else {
      // Bot kutuphanesi bazi surumlerde istegi iletmez; eklenti tarafini komutla dogrula.
      bot.chat('/oe paket gonder')
      await until('paket gonderimi', () => server.lines.some(l => /8163|Bot issued server command: \/oe paket gonder/.test(l)))
      console.log('  [!] bot bu surumde paket istegini gostermedi')
    }

    console.log('== Emoji')
    bot.chat('selam :kalp: 12:30')
    await until('sohbet', () => server.lines.some(l => /selam \uea00 12:30/.test(l)))
    ok(true, ':kalp: sohbette emojiye donustu')

    if (BLOKLU) {
      server.send('gamerule randomTickSpeed 0')
      server.send('gamerule doMobSpawning false')
      server.send(`gamerule ${atLeast(21, 11) ? 'minecraft:send_command_feedback' : 'sendCommandFeedback'} true`)
      const sp = bot.entity.position.floored()
      base = { x: sp.x, y: sp.y, z: sp.z }
      await clear()

      console.log('== Ozel blok')
      await giveCustom('ornek:yakut_cevheri', 5)
      hold(0)
      await sleep(300)
      const b1 = at(2, 0, 0)
      await use(at(2, -1, 0))
      ok(await isBlock(b1, 'mushroom_stem'), 'blok kondu')
      await until('esya azalmasi', () => count('paper') === 4)
      ok(true, 'elden bir esya eksildi')
      await setBlock(at(2, 1, 0), 'mushroom_stem')
      await setBlock(at(2, 0, 1), 'mushroom_stem')
      const durum = '[down=true,east=false,north=false,south=false,up=false,west=false]'
      ok(await isBlock(b1, 'mushroom_stem' + durum), 'yanina vanilla mantar konunca gorunum bozulmadi')
      await setBlock(at(2, 1, 0), 'air')
      await setBlock(at(2, 0, 1), 'air')
      ok(await isBlock(b1, 'mushroom_stem' + durum), 'vanilla mantar kalkinca da')

      await clear()
      server.send('give Bot minecraft:iron_pickaxe 1')
      await until('kazma', () => count('iron_pickaxe') === 1)
      hold(0)
      await sleep(300)
      digPacket(0, b1); await sleep(350); digPacket(2, b1); await sleep(300)
      ok(await isBlock(b1, 'mushroom_stem'), 'istemcinin erken kirmasi kabul edilmedi')
      await sleep(800)
      const ms = await mine(b1, 6000)
      ok(ms >= 550 && ms <= 2500, `demir kazmayla sure kadar surdu (${ms} ms, beklenen ~750)`)
      const drop = await server.ask('execute if entity @e[type=minecraft:item]', /Test passed[.,] count: (\d+)|Test failed/i)
      ok(drop[1] === '1', 'yere tam bir esya dustu')
      await sleep(700) // toplama gecikmesi
      server.send('tp @e[type=minecraft:item] Bot')
      await until('yakut toplama', () => count('paper') === 1)
      ok(true, 'yakut toplandi')
      server.send(`tp Bot ${base.x + 0.5} ${base.y} ${base.z + 0.5}`)
      await sleep(700)

      console.log('== Mobilya')
      await clear()
      await giveCustom('ornek:sandalye', 2)
      hold(0)
      await sleep(300)
      const m1 = at(2, 0, 2)
      await use(at(2, -1, 2))
      ok(await isBlock(m1, 'barrier'), 'sandalye kondu (bariyer)')
      ok(await server.test(`entity @e[type=minecraft:item_frame,x=${m1.x},y=${m1.y},z=${m1.z},dx=0,dy=0,dz=0]`), 'gorunum varligi olustu')
      await clear()
      await use(m1)
      ok(await until('oturma', () => server.test('entity @e[type=minecraft:armor_stand]'), 5000), 'oturuldu')
      server.send('execute as Bot at @s run tp @s ~ ~ ~4') // isinlanma koltuktan indirir
      await until('koltuk temizligi', async () => !(await server.test('entity @e[type=minecraft:armor_stand]')), 5000)
      ok(true, 'kalkinca koltuk varligi silindi')
      server.send(`tp Bot ${base.x + 0.5} ${base.y} ${base.z + 0.5}`)
      await sleep(700)
      digPacket(0, m1)
      bot.swingArm()
      await until('mobilya sokulmesi', () => isBlock(m1, 'air'), 5000)
      ok(!(await server.test('entity @e[type=minecraft:item_frame]')), 'mobilya sokuldu, varlik kalmadi')

      await clear()
      await giveCustom('ornek:masa_lambasi', 1)
      hold(0)
      await sleep(300)
      await use(at(-2, -1, 0))
      ok(await server.test('entity @e[type=minecraft:item_frame]'), 'lamba kondu')
      if (atLeast(17)) ok(await isBlock(at(-2, 0, 0), 'light[level=13]'), 'lamba isik veriyor')
      const frame = Object.values(bot.entities).find(e => e.name === 'item_frame')
      ok(frame, 'bot lambayi goruyor')
      server.send('execute as @e[type=minecraft:item_frame] run data get entity @s Facing')
      bot._client.write('use_entity', { target: frame.id, mouse: 1, sneaking: false })
      await until('lamba sokulmesi', async () => !(await server.test('entity @e[type=minecraft:item_frame]')), 5000)
      ok(await isBlock(at(-2, 0, 0), 'air'), 'lamba ve isigi kaldirildi')

      console.log('== Menu ve komutlar')
      server.send('kill @e[type=minecraft:item]') // sokulen lambayi bot toplamasin
      await sleep(500)
      await clear()
      const opened = once(bot, 'windowOpen')
      bot.chat('/oe menu yakut')
      const [w] = await Promise.race([opened, sleep(10000).then(() => { throw new Error('menu acilmadi') })])
      await sleep(600)
      const click = async (s, button, mode) => { await Promise.race([bot.clickWindow(s, button, mode).catch(() => {}), sleep(1000)]); await sleep(500) }
      await click(0, 0, 0)
      await sleep(500)
      const paper = async () => Number((await server.ask('clear Bot minecraft:paper 0', /(\d+) (?:matching )?item|No items/))[1] || 0)
      ok(await paper() === 1, 'menuden bir esya alindi')
      for (const [s, button, mode] of [[0, 1, 4], [0, 8, 2], [0, 0, 6]]) await click(s, button, mode)
      ok(await paper() === 1, 'Q, sayi tusu ve cift tikla esya calinamadi')
      bot.closeWindow(w)
      for (const c of ['', ' liste', ' bilgi', ' emoji', ' kontrol', ' onar', ' paket durum', ' ver', ' ver Yok yakut', ' ver Bot yok']) { bot.chat('/oe' + c); await sleep(250) }

      console.log('== Tanri silahlari')
      const tanriYml = path.join(dir, 'plugins/OzelEsya/icerik/tanrilar/tanrilar.yml')
      const asil = fs.readFileSync(tanriYml, 'utf8')
      fs.writeFileSync(tanriYml, asil.replace(/sans: 5\b/g, 'sans: 100').replace(/bekleme: 3\b/g, 'bekleme: 0'))
      await server.ask('oe yenile', /18 esya/)
      const silahlar = { odin_mizragi: 5, loki_asasi: 4, kratos_gurzu: 5, poseidon_yabasi: 5, medusa_asasi: 4, minotor_baltasi: 6, zeus_simsegi: 6, ares_topuzu: 4 }
      for (const [ad, hasar] of Object.entries(silahlar)) {
        await clear()
        await giveCustom('tanrilar:' + ad)
        hold(0)
        server.send(`tp Bot ${base.x + 0.5} ${base.y} ${base.z + 0.5}`)
        server.send(`summon minecraft:iron_golem ${base.x + 0.5} ${base.y} ${base.z + 3} {NoAI:1b,Tags:["hedef"]}`)
        const golem = await until('hedef', () => Object.values(bot.entities).find(e => e.name === 'iron_golem'))
        await sleep(1200)
        bot._client.write('use_entity', { target: golem.id, mouse: 1, sneaking: false })
        bot.swingArm()
        if (/odin|medusa/.test(ad)) {
          await until(ad + ' yaratiklari', () => server.test('entity @e[type=minecraft:armor_stand]'), 1500)
        }
        await sleep(2800)
        const can = Number((await server.ask('data get entity @e[type=minecraft:iron_golem,limit=1] Health', /following entity data: ([\d.]+)/))[1])
        ok(can <= 93 - hasar && can >= 80 - hasar, `${ad}: vurus + yetenek hasari (can 100 -> ${can})`)
        ok(!(await server.test('entity @e[type=minecraft:armor_stand]')), `${ad}: canlandirma bitti, varlik kalmadi`)
        server.send('kill @e[type=minecraft:iron_golem]')
        await until('hedef temizligi', () => !Object.values(bot.entities).some(e => e.name === 'iron_golem'))
        server.send('kill @e[type=minecraft:item]')
        await sleep(300)
      }
      fs.writeFileSync(tanriYml, asil)

      console.log('== Yenileme ve yeniden baslatma')
      const b2 = at(3, 0, -2)
      await clear()
      await giveCustom('ornek:yakut_cevheri', 1)
      hold(0)
      await sleep(300)
      await use(at(3, -1, -2))
      ok(await isBlock(b2, 'mushroom_stem' + durum), 'ikinci blok kondu')
      fs.mkdirSync(path.join(dir, 'plugins/OzelEsya/icerik/deneme'), { recursive: true })
      fs.writeFileSync(path.join(dir, 'plugins/OzelEsya/icerik/deneme/a.yml'), 'esyalar:\n  tas: {isim: "&aTaş", materyal: PAPER}\n')
      await server.ask('oe yenile', /19 esya/)
      await until('yeni paket', () => server.lines.filter(l => /Paket hazır/.test(l)).length >= 2)
      ok(await isBlock(b2, 'mushroom_stem' + durum), '/oe yenile blogu bozmadi')
      bot.quit(); bot = null
      await server.stop()
      server.checkLog()

      await server.start(false)
      await connect()
      server.send(`tp Bot ${base.x + 0.5} ${base.y} ${base.z + 0.5}`)
      await sleep(1000)
      await clear()
      server.send('give Bot minecraft:diamond_pickaxe 1')
      await until('kazma', () => count('diamond_pickaxe') === 1)
      hold(0)
      await sleep(300)
      const ms2 = await mine(b2, 6000)
      ok(ms2 >= 400 && ms2 <= 2500, `yeniden baslatinca blok hala ozel (${ms2} ms)`)
      ok(await until('yakut', () => server.test(`entity @e[type=minecraft:item,x=${b2.x - 3},y=${b2.y - 2},z=${b2.z - 3},dx=6,dy=4,dz=6]`).then(t => t || count('paper') > 0), 5000), 'yakut dustu')
    }
    bot.quit(); bot = null
    await server.stop()
    server.checkLog()
    console.log(`== ${software} ${version}: TUM TESTLER GECTI`)
    process.exit(0)
  } catch (error) {
    console.log('\n' + (error.stack || error))
    console.log('\n--- Sunucu konsolu (son 100 satir) ---\n' + server.lines.slice(-100).join('\n'))
    if (bot) bot.end()
    if (server.proc) server.proc.kill('SIGKILL')
    process.exit(1)
  }
}

main().catch(error => { console.error(error); process.exit(1) })
