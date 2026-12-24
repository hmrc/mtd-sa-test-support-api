/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createAmendCodingOutUnderpayments

import api.models.errors.*
import api.support.IntegrationBaseSpec
import play.api.libs.json.*
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import play.api.libs.ws.{WSRequest, WSResponse}
import play.api.test.Helpers.*
import v1.createAmendCodingOutUnderpayments.fixture.CreateAmendCodingOutUnderpaymentsFixture.{
  downstreamResponseJson,
  mtdRequestBodyJson,
  mtdResponseJson
}

class CreateAmendCodingOutUnderpaymentsControllerISpec extends IntegrationBaseSpec {

  private val allInvalidValuesRequestBodyJson: JsValue = Json.parse(
    """
      |{
      |  "taxCodeComponents": {
      |    "selfAssessmentUnderpayment": [{ "amount": -1, "relatedTaxYear": "2026" }],
      |    "payeUnderpayment": [{ "amount": 1.234, "relatedTaxYear": "2026-28" }],
      |    "debt": [{ "amount": 1999.99 }],
      |    "inYearAdjustment": { "amount": 1999.99, "relatedTaxYear": "2026" }
      |  }
      |}
    """.stripMargin
  )

  private val allInvalidValuesRequestErrors: List[MtdError] = List(
    TaxYearFormatError.withPaths(
      List("/taxCodeComponents/selfAssessmentUnderpayment/0/relatedTaxYear", "/taxCodeComponents/inYearAdjustment/relatedTaxYear")),
    ValueFormatError.copy(
      paths = Some(List("/taxCodeComponents/selfAssessmentUnderpayment/0/amount", "/taxCodeComponents/payeUnderpayment/0/amount"))),
    RuleTaxYearRangeInvalidError.withPath("/taxCodeComponents/payeUnderpayment/0/relatedTaxYear")
  )

  private val wrappedErrors: ErrorWrapper = ErrorWrapper(
    correlationId = "ignored",
    error = BadRequestError,
    errors = Some(allInvalidValuesRequestErrors)
  )

  "Calling the 'Create or Amend Test Coding Out Underpayments and Debt Amounts' endpoint" should {
    "return a 200 status code" when {
      "a valid request is made" in new Test {
        override def setupStubs(): Unit = DownstreamStub.onSuccess(
          method = PUT,
          uri = downstreamUri,
          status = OK,
          body = downstreamResponseJson
        )

        val response: WSResponse = await(request().put(mtdRequestBodyJson))

        response.status shouldBe OK
        response.json shouldBe mtdResponseJson
        response.header("Content-Type") shouldBe Some("application/json")
        response.header("X-CorrelationId").nonEmpty shouldBe true
      }
    }

    "return error according to spec" when {
      def validationErrorTest(requestNino: String,
                              requestTaxYear: String,
                              requestBody: JsValue,
                              expectedStatus: Int,
                              expectedError: MtdError,
                              expectedErrors: Option[ErrorWrapper]): Unit = {
        s"validation fails with ${expectedError.code} error" in new Test {
          override val nino: String    = requestNino
          override val taxYear: String = requestTaxYear

          val response: WSResponse = await(request().put(requestBody))

          response.status shouldBe expectedStatus
          response.json shouldBe expectedErrors.fold(expectedError.asJson)(Json.toJson(_))
          response.header("Content-Type") shouldBe Some("application/json")
          response.header("X-CorrelationId").nonEmpty shouldBe true
        }
      }

      val validationInput: Seq[(String, String, JsValue, Int, MtdError, Option[ErrorWrapper])] = List(
        ("AA1123A", "2026-27", mtdRequestBodyJson, BAD_REQUEST, NinoFormatError, None),
        ("AA123456A", "2026", mtdRequestBodyJson, BAD_REQUEST, TaxYearFormatError, None),
        ("AA123456A", "2026-28", mtdRequestBodyJson, BAD_REQUEST, RuleTaxYearRangeInvalidError, None),
        ("AA123456A", "2025-26", mtdRequestBodyJson, BAD_REQUEST, RuleTaxYearNotSupportedError, None),
        ("AA123456A", "2026-27", JsObject.empty, BAD_REQUEST, RuleIncorrectOrEmptyBodyError, None),
        ("AA123456A", "2026-27", allInvalidValuesRequestBodyJson, BAD_REQUEST, BadRequestError, Some(wrappedErrors))
      )

      validationInput.foreach(validationErrorTest.tupled)

      def serviceErrorTest(stubErrorStatus: Int, stubErrorCode: String, expectedStatus: Int, expectedError: MtdError): Unit = {
        s"stub returns a code $stubErrorCode error and status $stubErrorStatus" in new Test {
          override def setupStubs(): Unit = DownstreamStub.onError(
            method = PUT,
            uri = downstreamUri,
            errorStatus = stubErrorStatus,
            errorBody = downstreamErrorBody(stubErrorCode)
          )

          val response: WSResponse = await(request().put(mtdRequestBodyJson))
          response.json shouldBe expectedError.asJson
          response.status shouldBe expectedStatus
          response.header("X-CorrelationId").nonEmpty shouldBe true
          response.header("Content-Type") shouldBe Some("application/json")
        }
      }

      val serviceInput: Seq[(Int, String, Int, MtdError)] = List(
        (INTERNAL_SERVER_ERROR, "SERVER_ERROR", INTERNAL_SERVER_ERROR, InternalError),
        (SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", INTERNAL_SERVER_ERROR, InternalError)
      )

      serviceInput.foreach(serviceErrorTest.tupled)
    }
  }

  private trait Test {
    val nino: String    = "AA123456A"
    val taxYear: String = "2026-27"

    val downstreamUri: String = s"/test-support/accounts/self-assessment/collection/tax-code/$nino/26-27"

    def setupStubs(): Unit = ()

    def request(): WSRequest = {
      AuthStub.authorised()
      setupStubs()
      buildRequest(s"/accounts/self-assessment/$nino/$taxYear/collection/tax-code")
        .withHttpHeaders(
          (ACCEPT, "application/vnd.hmrc.1.0+json"),
          (AUTHORIZATION, "Bearer 123"),
          ("X-Client-Id", "Abc1Def2Ghi3Jkl4Mno5Pqr6Stu7")
        )
    }

  }

}
