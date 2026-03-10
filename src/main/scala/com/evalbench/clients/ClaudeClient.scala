package com.evalbench.clients

import cats.effect.IO

trait ClaudeClient {
  def complete(prompt: String, model: String): IO[String]
  def tokenCount(text: String): Int
}

class MockClaudeClient extends ClaudeClient {
  private var callCount: Int = 0
  private var customResponses: Map[String, String] = Map.empty

  def setResponse(contains: String, response: String): Unit = {
    customResponses = customResponses + (contains.toLowerCase -> response)
  }

  def getCallCount: Int = callCount

  override def complete(prompt: String, model: String): IO[String] = IO {
    callCount += 1
    val lower = prompt.toLowerCase

    customResponses.find { case (k, _) => lower.contains(k) } match {
      case Some((_, v)) => v
      case None =>
        if (lower.contains("summarize") || lower.contains("summary")) {
          "This is a concise summary covering the key points of the provided content with accuracy and relevance."
        } else if (lower.contains("classify") || lower.contains("classification")) {
          "Category: Technology. Confidence: 0.92. The content primarily discusses technical concepts and implementations."
        } else if (lower.contains("code") || lower.contains("programming")) {
          "def solution(): return sorted(data, key=lambda x: x.score, reverse=True)"
        } else if (lower.contains("question") || lower.contains("answer")) {
          "Based on the provided context, the answer is: The process involves three main steps that build upon each other."
        } else {
          s"This is a comprehensive response from $model addressing the prompt about: ${prompt.take(50)}"
        }
    }
  }

  override def tokenCount(text: String): Int = math.max(1, text.length / 4)
}
