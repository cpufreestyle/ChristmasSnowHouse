package com.trae.pico.christmas.content.demo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.tracking.hand.*
import com.pico.spatial.tracking.hmd.*
import kotlinx.coroutines.yield
import kotlin.math.*

private const val TAG = "Northlight"
// Only the debug source set declares a receiver. Consume events on the scene thread.
internal val previewEvents=java.util.concurrent.ConcurrentLinkedQueue<Int>()
private const val GRAB_FACTOR=1.5f
private const val RING_SCALE=.027f
private const val STAR_SCALE=.047f
private const val RING_RADIUS=RING_SCALE*1.65f*GRAB_FACTOR
private const val STAR_RADIUS=STAR_SCALE*.55f*GRAB_FACTOR
private const val LIFT=.02f
private const val FLIGHT=.66f
private const val ROUND = 45f
private const val TAU = 6.2831853f
private fun ease(x:Float):Float {
    val t=x.coerceIn(0f,1f)
    return t*t*(3-2*t)
}
private fun Entity.pose(p:Vector3, scale:Float=1f, yaw:Float=0f, tilt:Float=0f, pitch:Float=0f) {
    components[TransformComponent::class.java]?.apply {
        setPosition(p)
        setScaleVector(Vector3(scale,scale,scale))
        setEulerAngles(EulerAngles(pitch,yaw,tilt))
    }
}
private fun Entity.hide() = pose(Vector3(0f,-10f,0f),.001f)
private val fingertips=intArrayOf(5,10,15,20,25)
private class Catcher(val star:Entity,val tips:List<Entity>,val halos:List<Entity>,
                      val trail:List<Entity>,val sparks:List<Entity>) {
    private val samples=Array(trail.size){Vector3.ZERO}
    private var sampled=-1f
    fun clearHand(){
        tips.forEach { it.hide() }
        halos.forEach { it.hide() }
        trail.forEach { it.hide() }
        sampled=-1f
    }
    fun lightHand(pose:HandPose?,t:Float,yaw:Float){
        val joints=pose?.handJoints
        val index=joints?.getOrNull(10)?.position
        if(index==null){clearHand();return}
        tips.forEachIndexed { i,tip ->
            val p=joints.getOrNull(fingertips[i])?.position
            if(p==null){
                tip.hide()
                halos.getOrNull(i)?.hide()
            }else{
                tip.pose(p,if(i<2) .74f else .37f)
                halos.getOrNull(i)?.components?.get(TransformComponent::class.java)?.apply {
                    setPosition(p)
                    val r=if(held) .021f else .014f
                    setScaleVector(Vector3(r,r,r))
                    setEulerAngles(EulerAngles(90f,yaw,0f))
                }
            }
        }
        // Sample by time so the trail length is independent of display refresh rate.
        if(sampled<0 || t-sampled>.15f || Vector3.distance(index,samples[0])>.14f){
            samples.fill(index)
            sampled=t
        }else if(t-sampled>=.032f){
            for(i in samples.lastIndex downTo 1)samples[i]=samples[i-1]
            samples[0]=index
            sampled=t
        }
        trail.forEachIndexed { i,spark ->
            val p=samples[i]
            if(Vector3.distance(p,index)<.007f)spark.hide()
            else spark.pose(p+Vector3.UP*(.002f*sin(13*t+i*2f)),.43f*(1f-i.toFloat()/trail.size))
        }
    }
    var closed=false
    var held=false
    var grab=Vector3.ZERO
    var last=Vector3.ZERO
    var lastSeen=-10f
    var launch=-10f
    var from=Vector3.ZERO
    var peakLift=0f
    var dual=false
    var perfect=false
    var flying=false
}
class StarDemoScene(private val context:android.content.Context) {
    private lateinit var heroGift:Entity
    private lateinit var seam:List<Entity>
    private lateinit var edgeLight:UnlitMaterial
    private lateinit var edges:List<Entity>
    private var previewHit=-20f
    private lateinit var highlights:List<Entity>
    private lateinit var cabinGlow:Entity
    private var previewPull=-1f
    private var pull=0f
    private var twinHit=-20f
    private var previewRound=false
    private lateinit var rimLight:Entity
    private var rimOn=false
    private lateinit var robot:Entity
    private lateinit var giftDust:Entity
    private lateinit var giftFlash:Entity
    private lateinit var shadow:Entity
    private lateinit var carriageShadow:Entity
    private lateinit var cabinShadow:Entity
    private lateinit var pineShadow:Entity
    private lateinit var keyLight:Entity
    private lateinit var pool:Entity
    private lateinit var lamp:Entity
    private lateinit var robotHalo:Entity
    private var swimController:com.pico.spatial.core.ecs.animation.AnimationPlaybackController?=null
    private var lastCheck=-10f
    private lateinit var train:Entity
    private lateinit var rail:Entity
    private var ready=false
    private val starts=arrayOfNulls<Vector3>(2)
    private val dots=mutableListOf<Entity>()
    private val teach=mutableListOf<Entity>()
    private var focus=-1f
    private var opened=-1f
    private val unlock=FloatArray(6){-1f}
    private fun growth(i:Int,t:Float)=if(unlock[i]<0f)0f else ease((t-unlock[i])/.74f)
    private fun toys(t:Float,home:Vector3,age:Float) {
        val a=baseYaw
        val deg=a*57.29578f
        val base=home+offset(0f,-.716f,-2.14f,a)
        val track=growth(3,t)
        val theta=if(unlock[3]<0f)0f else (t-unlock[3])*1.24f-2.5f
        rail.pose(base,max(.001f,track),deg)
        train.pose(base+offset(.89f*sin(theta)*track,.012f,.89f*cos(theta)*track,a),max(.001f,.228f*track),deg+theta*57.29578f)
        pool.pose(base+Vector3.UP*(-.028f),max(.001f,1.25f*track),deg)
        val spot=base+offset(.89f*sin(theta)*track,-.013f,.89f*cos(theta)*track,a)
        carriageShadow.pose(spot,max(.001f,.29f*track),deg)
        lamp.pose(spot+offset(.204f*track*cos(theta),.011f,-.204f*track*sin(theta),a),max(.001f,.213f*track),deg)
        val ageBot=if(unlock[4]<0f)-1f else t-unlock[4]
        if(ageBot<0f){
            robot.hide();robotHalo.hide();shadow.hide()
        } else {
            // Keep the whole toy outside the 0.89 m rail, below the return flight.
            val dock=base+offset(-.713f,-.065f,.79f,a)
            val u=(ageBot/.6f).coerceIn(0f,1f)-1f
            val pop=1f+2.7f*u*u*u+1.7f*u*u
            robot.pose(dock,max(.001f,.30f*pop),deg+29f+3f*sin(t*2f))
            shadow.pose(dock-Vector3.UP*.003f,max(.001f,.18f*pop),deg)
            val pulse=ease(ageBot/.29f)*(1f-ease((ageBot-.52f)/.55f))
            if(pulse<=0f)robotHalo.hide()
            else robotHalo.pose(dock+offset(-.056f,.103f,-.111f,a),.30f*pulse,deg+33f,pitch=68f)
        }
        // A brief amber core followed by a slower expanding field of warm sparks.
        if(age in .23f..1.95f){
            val bloom=ease((age-.23f)/.29f)*(1-ease((age-.52f)/.52f))
            val flare=ease((age-.23f)/.55f)*(1-ease((age-.81f)/1.14f))
            giftFlash.pose(home+offset(0f,0f,-.52f,a),.001f+.31f*bloom,deg,pitch=90f)
            giftDust.pose(home+offset(0f,.045f*flare,-.59f,a),.001f+.39f*flare,deg+age*17f)
        }else{
            giftFlash.hide()
            giftDust.hide()
        }
        // Keep the ribbon and clasp attached. Collapse into the starburst before the whale rises.
        val visible=age<.78f
        if(visible!=rimOn){
            rimOn=visible
            rimLight.components.set(DirectionalLightComponent(Color4(1f,.49f,.16f,1f),if(visible) 185f else 0f,false))
        }
        if(visible){
            rimLight.pose(home)
            rimLight.components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(-22f,deg+143f,0f))
            val burst=ease(age/.28f)
            val fade=ease((age-.28f)/.5f)
            val tension=if(age<0f)pull else 1f-fade
            val shake=.0028f*tension
            val p=home+offset(shake*sin(t*72),.015f*sin(TAU*t/3.5f)+.035f*burst+shake*cos(t*83),-.67f,a)
            val size=max(.001f,.148f*(1+.12f*burst)*(1-fade))
            heroGift.pose(p,size,deg-25f+5f*sin(TAU*t/14f),pitch=10f)
            // Two emissive strips in gift-local space, along the front and right lid edges.
            if(tension>0f)edgeLight.setBaseColor(Color4(.38f+.62f*tension,.12f+.67f*tension,.025f+.26f*tension,1f))
            edges.forEachIndexed { i,e ->
                if(tension<=0f)e.hide()
                else e.pose(if(i==2)Vector3(.713f,.006f,0f) else Vector3(if(i==0)-.416f else .416f,.006f,.723f))
            }
            seam.forEachIndexed { i,glow ->
                if(tension<=0f)glow.hide() else {
                    glow.pose(if(i==0)Vector3(0f,.006f,.745f) else Vector3(.725f,.006f,0f),
                        yaw=90f*i,pitch=90f)
                    glow.components[TransformComponent::class.java]?.setScaleVector(
                        Vector3(.69f+.13f*tension,1f,.024f+.30f*tension))
                }
            }
        } else heroGift.hide()
    }
    private val hands=HandTrackingProvider()
    private val head=HMDTrackingProvider()
    private val roots=mutableListOf<Entity>()
    private val players=mutableListOf<Catcher>()
    private lateinit var snow:Entity
    private lateinit var snowDust:List<Entity>
    private lateinit var sledTrail:List<Entity>
    private lateinit var dial:Entity
    private lateinit var plume:Entity
    private lateinit var nova:Entity
    private lateinit var twinDust:Entity
    // HUD lower edge is at (0.66 - 0.099 * 0.72 / 2) / 1.176 = 0.531 of depth.
    // A unit-radius, camera-parallel burst keeps its entire footprint below 0.46.
    private fun dustRoom(p:Vector3):Float {
        val delta=p-eye
        val depth=Vector3.dot(delta,offset(0f,0f,-1f))
        return if(depth<.1f) 0f else .46f*depth-delta.y
    }
    private fun spray(node:Entity,pos:Vector3,age:Float,spin:Float) {
        val u=age/1.06f
        val radius=min(.267f*ease(u/.4f)*(1-ease((u-.4f)/.6f)),dustRoom(pos))
        if(u !in 0f..1f || radius<.002f)node.hide()
        else node.pose(pos,radius,yaw*57.29578f,spin*(.2f+u))
    }
    private val rings=mutableListOf<Entity>()
    private val dust=mutableListOf<Entity>()
    private lateinit var island:Entity
    private lateinit var deer:Entity
    private lateinit var tree:Entity
    private lateinit var house:Entity
    private lateinit var sled:Entity
    private lateinit var board:Entity
    private lateinit var ink:UnlitMaterial
    private var lastText=""
    private var active=false
    private var requested=false
    private var center:Vector3?=null
    private var eye=Vector3.ZERO
    private var yaw=0f
    private var baseYaw=0f
    private var target=Vector3.ZERO
    private var orbiting=false
    private var begin=-1f
    private var score=0
    private var combo=0
    private var best=0
    private var feeds=0
    private var hit=-20f
    private var burst=Vector3.ZERO
    private var text=""
    private var lastLap=-1
    private var ended=false
    private var sound:android.media.MediaPlayer?=null
    private val epoch=java.lang.System.nanoTime()
    private val now get()=(java.lang.System.nanoTime()-epoch)*1e-9f
    private fun track() {
        if(active)return
        val permission="com.picovr.permission.HAND_TRACKING"
        if(context.checkSelfPermission(permission)!=0) {
            if(!requested) {
                requested=true
                val owner=generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
                    .filterIsInstance<android.app.Activity>().firstOrNull()
                Log.i(TAG,"permission owner=$owner")
                owner?.requestPermissions(arrayOf(permission),74)
            }
            return
        }
        Log.i(TAG,"Hand tracking ${hands.start()}")
        active=true
    }
    private fun label(s:String) {
        if(s==lastText)return
        lastText=s
        val b=Bitmap.createBitmap(768,88,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        c.drawColor(0xff091934.toInt())
        val border=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color=0xffd9a764.toInt()
            style=Paint.Style.STROKE
            strokeWidth=2.5f
        }
        c.drawRoundRect(5f,5f,763f,83f,25f,25f,border)
        for(x in listOf(36f,732f)){
            c.save()
            c.rotate(45f,x,44f)
            c.drawRect(x-9,35f,x+9,53f,border)
            c.restore()
        }
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color=0xffffdb86.toInt()
            textAlign=Paint.Align.CENTER
            textSize=42f
            isFakeBoldText=true
            textSize*=min(1f,625f/measureText(s))
        }
        c.drawText(s,384f,44f-(p.ascent()+p.descent())/2,p)
        ink.setBaseColorTexture(TextureResource.create(b))
    }
    suspend fun build(c:SpatialViewContent) {
        head.start()
        track()
        fun attach(e:Entity):Entity {
            e.hide()
            roots.add(e)
            c.addEntity(e)
            return e
        }
        fun mat(r:Float,g:Float,b:Float)=UnlitMaterial.create().apply { setBaseColor(Color4(r,g,b,1f)) }
        keyLight=attach(Entity().apply {
            components.set(DirectionalLightComponent(Color4(1f,.64f,.34f,1f),710f,true))
        })
        val reflections=attach(Entity())
        val giftReflections=attach(Entity())
        giftReflections.pose(Vector3.ZERO)
        reflections.pose(Vector3.ZERO)
        TextureResource.load("winter.ktx",LoadType.FROM_ASSETS).use { texture ->
            val source=ImageBasedLightSource.Single(texture)
            reflections.components.set(ImageBasedLightComponent(source,8.5f))
            giftReflections.components.set(ImageBasedLightComponent(source,7.4f))
            reflections.components.set(StageEnvironmentLightingComponent(source,4f))
        }
        fun shade(node:Entity,metal:Boolean,probe:Entity=reflections) {
            if(node.components[ModelComponent::class.java]!=null){
                node.components.set(DynamicShadowComponent(true,true,false))
                if(metal)node.components.set(ImageBasedLightReceiverComponent(probe))
                else node.components.set(EnvironmentLightingSettingsComponent(.38f))
            }
            node.getChildren().forEach { shade(it,metal,probe) }
        }
        val metals=setOf("star","rail","clockwork","heroGift")
        val solids=metals+setOf("house","tree","village","sled","deer","train")
        suspend fun model(name:String):Entity {
            val e=Entity()
            e.addChild(context.assets.open("$name.glb").use { Entity.loadSuspend(it,ModelFormat.GLTF) })
            if(name in solids)shade(e,name in metals,if(name=="heroGift") giftReflections else reflections)
            yield()
            return e
        }
        ink=mat(1f,1f,1f)
        label("午夜玩具奇境    ✦    正在上发条")
        board=attach(ModelEntity(MeshResource.createBox(Vector3(.86f,.099f,.002f),.0009f),ink))
        val h=head.latestData?.hmdPose
        board.pose(Vector3(0f,h?.position?.y?:1.65f,-1.8f))
        dial=attach(model("orrery"))
        plume=attach(model("river"))
        nova=attach(model("stardust"))
        twinDust=attach(model("stardust"))
        island=Entity()
        val whale=Entity()
        val rig=context.assets.open("leviathan.glb").use { Entity.loadSuspend(it,ModelFormat.GLTF) }
        shade(rig,false)
        whale.addChild(rig)
        whale.pose(Vector3(0f,-.372f,0f),.51f)
        island.addChild(whale)
        snow=model("village")
        island.addChild(snow)
        cabinShadow=model("contact")
        pineShadow=model("contact")
        island.addChild(cabinShadow)
        island.addChild(pineShadow)
        tree=model("tree")
        house=model("house")
        deer=model("deer")
        listOf(tree,house,deer).forEach { island.addChild(it) }
        attach(island)
        sled=attach(model("sled"))
        heroGift=attach(model("heroGift"))
        edgeLight=mat(1f,.58f,.12f)
        edges=List(3){ i ->
            val dims=if(i==2)Vector3(.008f,.014f,1.34f) else Vector3(.48f,.014f,.008f)
            ModelEntity(MeshResource.createBox(dims,.002f),edgeLight).also { heroGift.addChild(it) }
        }
        seam=List(2){ model("lamp").also { heroGift.addChild(it) } }
        highlights=List(2){ attach(model("lamp")) }
        cabinGlow=model("lamp").also { island.addChild(it) }
        rimLight=attach(Entity())
        rail=attach(model("rail"))
        robot=attach(model("clockwork"))
        pool=attach(model("pool"))
        shadow=attach(model("contact"))
        carriageShadow=attach(model("contact"))
        lamp=attach(model("lamp"))
        robotHalo=attach(model("robotHalo"))
        giftDust=attach(model("giftDust"))
        giftFlash=attach(model("lamp"))
        train=attach(model("train"))
        val pin=MeshResource.createSphere(.004f)
        val gold=mat(1f,.65f,.17f)
        val pearl=mat(.91f,.94f,1f)
        val ice=mat(.56f,.81f,1f)
        repeat(64){ dots.add(attach(ModelEntity(pin,if(it%3==0)pearl else gold))) }
        teach.add(attach(model("teachL")))
        teach.add(attach(model("teachR")))
        val champagne=mat(1f,.84f,.51f)
        snowDust=List(26){i ->
            ModelEntity(pin,if(i%3==0)pearl else champagne).also { snow.addChild(it) }
        }
        sledTrail=List(22){i -> attach(ModelEntity(pin,if(i%5==0)champagne else gold)) }
        repeat(2){
            rings.add(attach(model("nimbus")))
            val star=attach(model("star"))
            players.add(Catcher(star,
                List(5){attach(ModelEntity(pin,champagne))},
                List(2){attach(model("lamp"))},
                List(7){attach(ModelEntity(pin,if(it%3==0)champagne else gold))},
                List(4){attach(ModelEntity(pin,gold))}))
        }
        repeat(28) { i ->
            val u=i/28f
            val r=.42f*(1-u)+.05f
            val light=ModelEntity(pin,pearl)
            light.pose(Vector3(r*cos(25*u),.12f+.8f*u,r*sin(25*u)),3.5f)
            tree.addChild(light)
        }
        repeat(175) {
            dust.add(attach(ModelEntity(pin,if(it%16==0)ice else gold)))
            if(it%20==0)yield()
        }
        best=context.getSharedPreferences("whale",0).getInt("best",0)
        val clips=rig.getAnimationResources()
        Log.i(TAG,"Whale clips="+clips.size)
        // PICO advances the skinned clip independently of the island transform.
        val stroke=clips.firstOrNull { it.getName()=="Swim" } ?: clips.singleOrNull()
        if(stroke!=null) swimController=rig.playAnimation(stroke.repeat(9999))
        else Log.e(TAG,"Missing Swim clip in leviathan.glb")
        Log.i(TAG,"Ready hand hunt")
    }
    private fun offset(x:Float,y:Float,z:Float,a:Float=yaw)=
        Vector3(x*cos(a)+z*sin(a),y,z*cos(a)-x*sin(a))
    private fun award(t:Float,dual:Boolean,perfect:Boolean) {
        combo=if(t-hit<4f) min(5,combo+1) else 1
        val points=100*combo+(if(perfect) 150 else 0)+(if(dual) 200 else 0)
        score+=points
        feeds++
        if(feeds<=5 && unlock[feeds]<0f)unlock[feeds]=t
        burst=target
        if(dual)twinHit=t
        text=(if(dual)"双星连击" else if(perfect)"神投" else "投喂")+"  ×$combo   +$points"
        hit=t
        Log.i(TAG,"$text feeds=$feeds score=$score")
    }
    private fun openGift(t:Float) {
        opened=t
        previewPull=-1f
        starts.fill(null)
        sound?.release()
        sound=android.media.MediaPlayer.create(context,com.trae.pico.christmas.R.raw.stardust)
        sound?.apply { isLooping=true;start();Log.i(TAG,"Music Stardust duration=$duration") }
    }
    private fun preview(key:Int,t:Float) {
        Log.i(TAG,"Preview $key")
        previewRound=true
        previewHit=if(key==1)-20f else t
        if(key==1 || opened<0 || ended || t-opened<3.21f){
            begin=-1f
            ended=false
            unlock.fill(-1f)
            starts.fill(null)
            players.forEach { it.held=false;it.flying=false;it.closed=false;it.launch=-10f }
            center=eye
            baseYaw=yaw
            ready=true
            focus=t-2.45f
            previewPull=-1f
            if(key==1){
                sound?.release()
                sound=null
                opened=-1f
                previewPull=t
            }else opened=t-4f
        }
    }
    private fun arc(from:Vector3,u:Float):Vector3 {
        val control=Vector3.lerp(from,target,.42f)+Vector3.UP*.36f
        return Vector3.lerp(Vector3.lerp(from,control,u),Vector3.lerp(control,target,u),u)
    }
    private fun highlight(i:Int,p:Vector3,near:Boolean,r:Float){
        if(near)highlights[i].pose(p+offset(0f,0f,.012f),r,yaw*57.29578f,pitch=90f)
        else highlights[i].hide()
    }
    private fun play(t:Float) {
        if(begin>=0)return
        begin=t
        ended=false
        feeds=0
        combo=0
        score=0
        lastLap=-1
        hit=-20f
        twinHit=-20f
        Log.i(TAG,"Round started")
    }
    private fun input(i:Int,g:Catcher,pinch:HandPinch?,pose:HandPose?,t:Float,elapsed:Float) {
        val side=2*i-1
        val wave=1f+floor(elapsed/15f).coerceIn(0f,2f)
        val phase=t*(1.3f+.45f*wave)+i*2.5f
        val spawn=eye+offset(side*.089f,-.085f,-.53f)
        val near=t-g.launch>FLIGHT+.24f && !ended && !g.held && !g.flying && pinch!=null &&
            Vector3.distance(spawn,pinch.pinchPose.position)<=STAR_RADIUS+.035f
        highlight(i,spawn,near,.059f)
        val valid=pose!=null && pinch!=null && Vector3.distance(pinch.pinchPose.position,eye)<1.35f
        g.lightHand(if(valid && !ended)pose else null,t,yaw*57.29578f)
        g.sparks.forEach { it.hide() }
        if(!valid) {
            if(t-g.lastSeen>.18f) {
                if(g.held) Log.i(TAG,"tracking lost: dropped $i")
                g.held=false
                g.closed=false
            }
        } else if(!ended) {
            g.lastSeen=t
            val p=pinch!!.pinchPose.position
            if(!g.held && !g.flying && pinch.pinchValue>.64f) {
                g.closed=true
                if(t-g.launch>FLIGHT+.24f && Vector3.distance(spawn,p)<=STAR_RADIUS) {
                    play(t)
                    g.held=true
                    g.grab=p
                    g.peakLift=0f
                    g.dual=false
                    val other=players[1-i]
                    if(other.held){other.dual=true;g.dual=true}
                    Log.i(TAG,"Grab $i $p")
                }
            }
            if(g.closed && pinch.pinchValue<.32f) {
                g.closed=false
                if(g.held) {
                    g.held=false
                    val lift=max(g.peakLift,p.y-g.grab.y)
                    if(lift>=LIFT){
                        g.from=g.last
                        g.perfect=lift>=.12f
                        g.launch=t
                        g.flying=true
                        Log.i(TAG,"Magnet $i lift=$lift dual=${g.dual}")
                    }
                }
            }
            if(g.held){
                g.last=p
                g.peakLift=max(g.peakLift,p.y-g.grab.y)
            }
        }
        val age=t-g.launch
        if(g.flying && age>=FLIGHT) {
            award(t,g.dual,g.perfect)
            g.flying=false
        }
        val u=ease(age/FLIGHT)
        val pos=when {
            g.held -> g.last
            g.flying -> arc(g.from,u)
            else -> spawn
        }
        val scale=when {
            g.held -> .052f
            g.flying -> .052f*(1-u*.7f)
            ended -> .001f
            else -> STAR_SCALE*ease((age-FLIGHT)/.24f)*(if(near)1.1f else 1f)
        }
        rings[i].pose(pos-offset(0f,0f,-.01f),scale*(1.07f+.085f*sin(t*4)),yaw*57.29578f,side*t*33)
        g.star.pose(pos,scale,yaw*57.29578f+24f*sin(phase),sin(phase)*19f+u*360f)
        if(g.held || g.flying) repeat(4){ j ->
            val a=t*9+j*1.57f
            g.sparks[j].pose(pos+offset(.044f*cos(a),.044f*sin(a),.02f*sin(2*a)),.67f)
        }
    }
    private fun winterLights(t:Float,body:Vector3,angle:Float){
        // The bank slopes down toward the tail. Fade each mote at both ends of its rise.
        snowDust.forEachIndexed { i,mote ->
            val phase=(i*.618034f+t*(.31f+.037f*(i%4)))%1f
            val x=-.34f+.59f*(i+.5f)/snowDust.size+.008f*sin(t*1.5f+i*4f)
            val y=.044f-.285f*x-.115f+.053f*phase+.006f*sin(i*7f)
            mote.pose(Vector3(x,y,.122f+.012f*sin(i*1.7f+t)),.001f+(.72f+.14f*(i%3))*sin(phase*3.14159f))
        }
        // Evaluate the same orbit slightly in the past, in the whale's moving frame.
        fun path(time:Float)=body+offset(.58f*cos(time*2),.46f+.09f*sin(time*3),.33f*sin(time*2),angle)
        sled.pose(path(t),max(.001f,.17f*growth(5,t)),angle*57.29578f+90f-t*114.59f)
        sledTrail.forEachIndexed { i,spark ->
            val u=(i+1f)/sledTrail.size
            val past=t-.05f-.32f*u
            val brightness=growth(5,past)*(1f-.82f*u)*(.92f+.18f*sin(6f*t+i*2.4f))
            if(brightness<=0f)spark.hide()
            else spark.pose(path(past)+Vector3.UP*(.006f*u*sin(i*3.7f+t*3f)-.012f*u*u),1.38f*brightness)
        }
    }
    fun tick() {
        track()
        val t=now
        val h=head.latestData?.hmdPose?:return
        eye=h.position
        val v=h.rotation.rotateVector(Vector3(0f,0f,-1f))
        if(abs(v.z)+abs(v.x)>.12f)yaw=atan2(-v.x,-v.z)
        val key=previewEvents.poll()?:0
        if(key!=0)preview(key,t)
        if(center==null || opened<0f){
            center=eye
            if(starts.all{it==null})baseYaw=yaw
        }
        val home=center!!
        val facing=Vector3.dot(v,(home+offset(0f,-.044f,-.67f,baseYaw)-eye).normalize())>.966f
        val data=if(active)hands.latestData else null
        val pinch=listOf(data?.leftPinch,data?.rightPinch)
        if(opened<0f && !ready){
            if(!facing)focus=-1f else if(focus<0f)focus=t
            if(focus>=0f && t-focus>=2.45f)ready=true
        }
        val fill=if(ready)1f else if(focus<0f)0f else ((t-focus)/2.45f).coerceIn(0f,1f)
        var spread=0f
        var caught=0
        if(opened<0f && ready && previewPull<0f){
            for(i in 0..1){
                val hand=pinch[i]
                val side=2*i-1
                val handle=home+offset(.082f*side,.062f,-.54f,baseYaw)
                if(hand==null || hand.pinchValue<.32f)starts[i]=null
                else if(starts[i]==null && hand.pinchValue>.66f && Vector3.distance(handle,hand.pinchPose.position)<=RING_RADIUS)starts[i]=hand.pinchPose.position
                val origin=starts[i]
                if(origin!=null && hand!=null){
                    caught++
                    spread+=max(0f,side*Vector3.dot(hand.pinchPose.position-origin,offset(1f,0f,0f,baseYaw)))
                }
            }
        }
        pull=when{
            previewPull>=0f -> ease((t-previewPull)/.48f)
            caught==2 -> (spread/.119f).coerceIn(0f,1f)
            else -> 0f
        }
        if(opened<0f && pull>=1f){
            Log.i(TAG,"Ribbon pulled spread=$spread")
            openGift(t)
        }
        if(opened<0f || t-opened<3.21f)highlights.forEach { it.hide() }
        teach.forEach { it.hide() }
        dots.forEach { it.hide() }
        if(opened<0f){
            val loop=(t-focus-2.45f)%2.5f
            val demo=ease((loop-.6f)/1.05f)*(1-ease((loop-1.95f)/.5f))
            if(!ready){
                dots.forEachIndexed { j,e ->
                    val q=TAU*j/dots.size
                    e.pose(home+offset(.264f*sin(q),.264f*cos(q)-.035f,-.893f,baseYaw),if(j<=fill*dots.size)1.48f else .36f)
                }
            } else for(i in 0..1){
                val side=2*i-1
                val p=home+offset(.082f*side,.062f,-.54f,baseYaw)
                val hand=pinch[i]?.pinchPose?.position
                val near=previewPull>=0f || starts[i]!=null || (hand!=null && Vector3.distance(hand,p)<RING_RADIUS+.035f)
                val handle=when{
                    previewPull>=0f -> p+offset(side*.105f*pull,0f,0f,baseYaw)
                    starts[i]!=null && hand!=null -> hand
                    else -> p
                }
                val end=if(near)handle else p+offset(side*.132f*demo,0f,0f,baseYaw)
                highlight(i,handle,near,.079f)
                teach[i].pose(end,.75f,baseYaw*57.29578f)
                for(j in 0..19){
                    val r=j/19f
                    dots[20*i+j].pose(Vector3.lerp(p,end,r)+Vector3.UP*(.008f*sin(r*3.14f)),if(j==19)1.63f else .62f)
                }
                rings[i].pose(handle,RING_SCALE*(if(near)1.1f else 1f),baseYaw*57.29578f,side*t*42)
            }
        }
        if(t-lastCheck>3f && t<130f){
            lastCheck=t
            Log.i(TAG,"Swim time="+swimController?.getTime());sound?.let { Log.i(TAG,"Music playing=${it.isPlaying} at=${it.currentPosition}") }
        }
        val ageBox=if(opened<0f)-1f else t-opened
        toys(t,home,ageBox)
        val emerge=ease((ageBox-.63f)/2.58f)
        keyLight.pose(home)
        keyLight.components[TransformComponent::class.java]?.setEulerAngles(
            EulerAngles(-47f,baseYaw*57.29578f-32f,0f))
        if(ageBox<3.21f){
            val leap=sin(emerge*3.14159f)
            val location=home+offset(.235f*sin(t*1.25f)*emerge,-.22f+.267f*emerge+.22f*leap+.078f*sin(t*1.76f)*emerge,-.67f-(.71f+.095f*cos(t*1.3f))*emerge,baseYaw)
            val degree=baseYaw*57.29578f
            island.pose(location,max(.001f,(1.26f+.142f*sin(t*1.3f))*emerge+.29f*leap),degree+18f*sin(t*.9f)*emerge,15f*leap+6f*cos(t*1.76f)*emerge)
            snow.hide()
            cabinGlow.hide()
            sledTrail.forEach { it.hide() }
            cabinShadow.hide()
            pineShadow.hide()
            house.hide()
            deer.hide()
            tree.hide()
            sled.hide()
            plume.hide()
            players.forEachIndexed { i,g ->
                g.star.hide()
                if(!ready || opened>=0f)rings[i].hide()
                g.clearHand()
                g.sparks.forEach { it.hide() }
            }
            dial.pose(home+offset(0f,.115f,-2.86f,baseYaw),.97f,degree,5f*sin(.6f*t))
            val pulse=ease((ageBox-.16f)/1.85f)
            twinDust.hide()
            nova.hide()
            dust.forEachIndexed { i,e ->
                val q=i*2.39996f+t*.6f
                val r=.24f+.013f*(i%17)+pulse*.64f
                e.pose(home+offset(r*cos(q),r*sin(q)-.3f*pulse,.16f*sin(q*3f)-1.11f,baseYaw),.18f+.32f*abs(sin(t*2+i))+.38f*sin(pulse*3.14159f))
            }
            if(ageBox<0f){
                label(when{
                    !active->"请允许手部追踪"
                    !ready->"①    面向礼盒，等光环亮满"
                    caught==2->"向两边拉开    ←      →"
                    caught==1->"另一只手也捏住金环"
                    else->"②    双手捏住金环，向外拉"
                })
                board.pose(eye+offset(0f,.74f,-1.47f),.86f,yaw*57.29578f)
            }else board.hide()
            return
        }
        val elapsed=if(begin<0)0f else t-begin
        if(elapsed>=ROUND && !ended) {
            ended=true
            players.forEach { it.held=false;it.closed=false }
        }
        val swim=t
        val lap=floor(elapsed/15f).toInt()
        val part=elapsed%15f
        val orbit=if(begin<0||ended||t-previewHit<1.5f)0f else ease((part-9.4f)/5.55f)
        if(begin>=0 && !ended && lap!=lastLap && lastLap!=lap+10) {
            lastLap=lap
            Log.i(TAG,"Lap $lap")
        }
        orbiting=orbit in .08f.. .92f

        val angle=baseYaw+orbit*TAU
        val radius=1.38f+.095f*cos(swim*1.3f)
        val finish=ease((elapsed-ROUND)/1.8f)
        val x=.235f*sin(swim*1.25f)*(1-finish)
        val y=.047f+.078f*sin(swim*1.76f)+.43f*sin(orbit*3.14159f)-.22f*finish
        val body=eye+offset(x,y,-radius,angle)
        if(orbit>.47f && orbit<.53f && lastLap==lap) {
            Log.i(TAG,"Behind lap=$lap offset=${body-center!!}")
            lastLap=lap+10
        }
        val scale=1.26f+.142f*sin(swim*1.3f)+.14f*finish
        val heading=angle+.314f*sin(swim*.9f)
        val bank=6f*cos(swim*1.76f)
        val roll=bank*TAU/360f
        target=body+offset((-.39f*cos(roll)+.077f*sin(roll))*scale,
            (-.077f*cos(roll)-.39f*sin(roll))*scale,.09f*scale,heading)
        if(key==2 || key==3){
            play(t)
            if(key==2){
                if(unlock[1]<0f)unlock[1]=t-.74f
                unlock[2]=t-.74f
            }
            repeat(if(key==3)2 else 1){award(t,key==3,false)}
        }
        island.pose(body,scale,angle*57.29578f+18f*sin(swim*.9f),6f*cos(swim*1.76f))
        snow.pose(Vector3.ZERO,max(.001f,growth(1,t)))
        // Follow the snow bank slope y = .044 - .285*x, just above its crest.
        pineShadow.pose(Vector3(-.055f,.067f,0f),max(.001f,.085f*growth(1,t)),0f,-15.9f)
        cabinShadow.pose(Vector3(-.214f,.112f,.01f),max(.001f,.095f*growth(2,t)),0f,-15.9f)
        tree.pose(Vector3(-.055f,.058f,0f),max(.001f,.372f*growth(1,t)))
        house.pose(Vector3(-.214f,.097f,.015f),max(.001f,.21f*growth(2,t)),20f)
        deer.pose(Vector3(.125f,.007f+.008f*abs(sin(4*t)),0f),max(.001f,.19f*growth(1,t)),12f)
        val glow=growth(2,t)
        if(glow>0f)cabinGlow.pose(Vector3(-.214f,.135f,.096f),
            glow*(.066f+.085f*(1-ease((t-hit)/.85f))),pitch=90f)
        else cabinGlow.hide()
        winterLights(t,body,angle)

        input(0,players[0],data?.leftPinch,data?.left,t,elapsed)
        input(1,players[1],data?.rightPinch,data?.right,t,elapsed)
        val holder=players.firstOrNull{it.held}
        if(holder!=null && !orbiting){
            for(i in 1..22){
                val u=i/23f
                dots[i].pose(arc(holder.last,u),(.47f+.28f*u)*(1+.33f*sin(24*u-t*9)))
            }
        } else if(!ended && feeds==0 && !players.any{it.flying}){
            val u=(ageBox-3.21f)%3.05f
            val lift=ease((u-1.1f)/1.04f)
            val approach=1-ease(u/.85f)+ease((u-2.52f)/.51f)
            val s=eye+offset(.089f,-.085f,-.53f)
            val dest=s+offset(.071f*approach-.046f*lift,.147f*lift-.05f*approach,.023f)
            teach[1].pose(dest,.8f*(1-ease((u-2.3f)/.66f))+.001f,yaw*57.29578f)
            for(i in 0..13)dots[i].pose(s+offset(-.046f*i/13,.147f*i/13,.015f),.35f+.28f*sin(i*.45f-5*t))
        } else if(orbiting){
            val side=if(Vector3.dot(target-eye,offset(1f,0f,0f))>0)1 else -1
            for(i in 0..21)dots[i].pose(eye+offset(side*(.51f-.009f*i+.024f*sin(t*6)),.035f+.02f*sin(i*.17f),-.89f),1.4f-i*.057f)
        }
        val hint=when {
            !active -> "请在应用权限中允许手部追踪"
            holder!=null && feeds==0 -> "④    沿光点抬手，再松开"
            feeds==0 && !ended && !players.any{it.flying} -> "③    拇指和食指捏住金星"
            ended -> "本局 $score    最佳 ${max(best,score)}    投喂 $feeds"
            t-hit<1.15f && hit==previewHit && hit!=twinHit -> "雪屋亮灯   $score 分"
            t-hit<1.15f && (hit==twinHit || previewRound) -> "$text    $score 分"
            t-hit<1.15f && combo>0 && feeds in 1..5 -> listOf("","松林与驯鹿","雪屋亮灯","午夜列车","发条伙伴","飞天雪橇")[feeds]+"    ✦    $score 分"
            t-hit<1.15f -> "$text    $score 分"
            players.all{it.held} -> "双星合击    ↑    同时松手"
            orbiting -> "星鲸正在绕场   ·   继续投喂"
            lap>=1 && part<2.5f -> "第 ${lap+1} 波  ·  轻抬松手即可投喂"
            else -> "第 ${1+lap} 波     ${ceil(ROUND-elapsed).toInt()} 秒      $score 分"
        }
        label(hint)
        board.pose(eye+offset(0f,.66f,-1.176f),.72f,yaw*57.29578f)
        dial.pose(center!!+offset(0f,.115f,-2.86f,baseYaw),.97f+.028f*sin(t*2),baseYaw*57.29578f,5f*sin(.6f*t))
        plume.pose(body+offset(.478f*scale,(.033f+.0084f*bank)*scale,-.218f*scale,heading),.91f,heading*57.29578f+9f*sin(t),bank+6f*sin(t*2))
        val age=t-hit
        val twin=hit==twinHit
        val origin=Vector3.lerp(eye,burst,.68f)
        spray(nova,origin,age,26f)
        if(twin)spray(twinDust,origin+offset(.114f,-.031f,.008f),age-.14f,-57f)
        else twinDust.hide()
        dust.forEachIndexed { i,e ->
            if(i>=110){
                val p=i*2.4f
                val distance=1.3f+(i%16)*.14f
                val drift=.055f*sin(t*1.2f+p)
                val point=center!!+Vector3(sin(p)*distance+drift,1.35f-2.7f*((t*.097f+i*.618f)%1f),cos(p)*distance)
                if(dustRoom(point)<.025f)e.hide() else e.pose(point,.4f+.07f*(i%4))
            } else {
                val q=i/110f*TAU
                val a=q+t*2.1f
                val trail=body+offset(.69f*cos(q),.12f*sin(a*2)-.12f,.44f*sin(q),angle)
                if(i<24 && finish==0f && players.any{it.held}) {
                    val r=.123f+.013f*sin(t*7)
                    val point=target+offset(r*cos(q*110/24),r*sin(q*110/24),.21f,angle)
                    if(dustRoom(point)<.025f)e.hide() else e.pose(point,.68f)
                    return@forEachIndexed
                }
                val heart=center!!+offset(.52f*sin(q)*sin(q)*sin(q),.41f+.031f*(13*cos(q)-5*cos(2*q)-2*cos(3*q)-cos(4*q)),-1.8f,baseYaw)
                val point=Vector3.lerp(trail,heart,finish)
                if(dustRoom(point)<.025f)e.hide()
                else e.pose(point,.33f+.16f*sin(i*37f+4*t)+.55f*finish)
            }
        }
        if(elapsed>ROUND+5f) {
            if(!previewRound){
                best=max(best,score)
                context.getSharedPreferences("whale",0).edit().putInt("best",best).apply()
            }
            previewRound=false
            Log.i(TAG,"Round over feeds=$feeds score=$score")
            sound?.release()
            sound=null
            ready=false
            starts.fill(null)
            focus=-1f
            opened=-1f
            unlock.fill(-1f)
            feeds=0
            begin=-1f
            ended=false
            center=eye
            baseYaw=yaw
        }
    }
    fun dispose() {
        sound?.release()
        if(active) hands.stop()
        head.stop()
        roots.forEach { runCatching { it.destroy(true) } }
        roots.clear()
    }
}
