package com.example.xavier.data

import android.content.Context
import com.example.xavier.data.local.ZenoDatabase
import com.example.xavier.data.repository.ConversationRepository
import com.example.xavier.data.repository.MemoryRepository
import com.example.xavier.domain.engine.*

/**
 * Authoritative Central Dependency Provider for Project XAVIER.
 * Provides thread-safe, single-instance access to core cognitive engines,
 * robot communication pipelines, memory repositories, and AI routing.
 */
object DependencyProvider {

    @Volatile
    private var robotCommunicationPipeline: RobotCommunicationPipeline? = null

    @Volatile
    private var centralRobotCommandPipeline: CentralRobotCommandPipeline? = null

    @Volatile
    private var capabilityRegistry: CapabilityRegistry? = null

    @Volatile
    private var worldModelEngine: WorldModelEngine? = null

    @Volatile
    private var toolExecutionManager: ToolExecutionManager? = null

    @Volatile
    private var identityEngine: IdentityEngine? = null

    @Volatile
    private var curiosityEngine: CuriosityEngine? = null

    @Volatile
    private var localAiEngine: LiteRtLocalAiEngine? = null

    @Volatile
    private var modelManager: ModelManager? = null

    @Volatile
    private var aiRouter: AiRouter? = null

    @Volatile
    private var cognitiveLoop: XavierMindCognitiveLoop? = null

    @Volatile
    private var xavierCore: XavierCore? = null

    @Volatile
    private var voiceController: VoiceController? = null

    fun getRobotCommunicationPipeline(): RobotCommunicationPipeline {
        return robotCommunicationPipeline ?: synchronized(this) {
            robotCommunicationPipeline ?: RobotCommunicationPipeline().also {
                robotCommunicationPipeline = it
            }
        }
    }

    fun getCentralRobotCommandPipeline(): CentralRobotCommandPipeline {
        return centralRobotCommandPipeline ?: synchronized(this) {
            centralRobotCommandPipeline ?: CentralRobotCommandPipeline(
                getRobotCommunicationPipeline()
            ).also {
                centralRobotCommandPipeline = it
            }
        }
    }

    fun getCapabilityRegistry(): CapabilityRegistry {
        return capabilityRegistry ?: synchronized(this) {
            capabilityRegistry ?: CapabilityRegistry().also {
                capabilityRegistry = it
            }
        }
    }

    fun getWorldModelEngine(): WorldModelEngine {
        return worldModelEngine ?: synchronized(this) {
            worldModelEngine ?: WorldModelEngine().also {
                worldModelEngine = it
            }
        }
    }

    fun getToolExecutionManager(): ToolExecutionManager {
        return toolExecutionManager ?: synchronized(this) {
            toolExecutionManager ?: ToolExecutionManager(
                capabilityRegistry = getCapabilityRegistry(),
                actionExecutor = XavierActionExecutor(
                    robotConnector = getRobotCommunicationPipeline(),
                    robotCommandPipeline = getCentralRobotCommandPipeline(),
                    worldModelEngine = getWorldModelEngine()
                )
            ).also {
                toolExecutionManager = it
            }
        }
    }

    fun getIdentityEngine(): IdentityEngine {
        return identityEngine ?: synchronized(this) {
            identityEngine ?: IdentityEngine().also {
                identityEngine = it
            }
        }
    }

    fun getCuriosityEngine(): CuriosityEngine {
        return curiosityEngine ?: synchronized(this) {
            curiosityEngine ?: CuriosityEngine(getCapabilityRegistry()).also {
                curiosityEngine = it
            }
        }
    }

    fun getLocalAiEngine(): LiteRtLocalAiEngine {
        return localAiEngine ?: synchronized(this) {
            localAiEngine ?: LiteRtLocalAiEngine().also {
                localAiEngine = it
            }
        }
    }

    fun getModelManager(context: Context): ModelManager {
        return modelManager ?: synchronized(this) {
            modelManager ?: ModelManager(
                context = context.applicationContext,
                localAiEngine = getLocalAiEngine()
            ).also {
                modelManager = it
            }
        }
    }

    fun getAiRouter(): AiRouter {
        return aiRouter ?: synchronized(this) {
            aiRouter ?: AiRouter(
                localEngine = getLocalAiEngine(),
                geminiEngine = GeminiAiEngine(apiKeyProvider = { "" })
            ).also {
                aiRouter = it
            }
        }
    }

    fun getVoiceController(context: Context): VoiceController {
        return voiceController ?: synchronized(this) {
            voiceController ?: AndroidVoiceController(context.applicationContext).also {
                voiceController = it
            }
        }
    }

    fun getCognitiveLoop(context: Context): XavierMindCognitiveLoop {
        return cognitiveLoop ?: synchronized(this) {
            cognitiveLoop ?: XavierMindCognitiveLoop(
                aiRouter = getAiRouter(),
                identityEngine = getIdentityEngine(),
                worldModelEngine = getWorldModelEngine(),
                toolExecutionManager = getToolExecutionManager(),
                cognitiveMemoryDao = ZenoDatabase.getDatabase(context.applicationContext).cognitiveMemoryDao()
            ).also {
                cognitiveLoop = it
            }
        }
    }

    fun getXavierCore(context: Context): XavierCore {
        return xavierCore ?: synchronized(this) {
            xavierCore ?: XavierCore(
                identityEngine = getIdentityEngine(),
                aiRouter = getAiRouter(),
                cognitiveLoop = getCognitiveLoop(context),
                conversationManager = XavierConversationManager(
                    aiRouter = getAiRouter(),
                    conversationRepository = RepositoryProvider.getConversationRepository(context)
                ),
                curiosityEngine = getCuriosityEngine(),
                capabilityRegistry = getCapabilityRegistry(),
                worldModelEngine = getWorldModelEngine()
            ).also {
                xavierCore = it
            }
        }
    }
}
